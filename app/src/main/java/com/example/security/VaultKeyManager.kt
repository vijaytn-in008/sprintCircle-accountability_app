package com.example.security

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import com.example.data.model.CircleMember
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import java.security.PrivateKey
import java.security.PublicKey
import java.util.concurrent.ConcurrentHashMap

private const val TAG = "VaultKeyManager"

data class VaultInitResult(
    val ready: Boolean,
    val needsPassphraseRestore: Boolean,
    val hasRecoveryBackup: Boolean
)

data class UserVaultKeys(
    val vaultKey: ByteArray,
    val ecPrivateKey: PrivateKey,
    val ecPublicKey: PublicKey,
    val ecPublicKeyB64: String
)

/**
 * Manages client-side zero-knowledge encryption keys:
 * - Per-user 256-bit AES Vault Key + EC P-256 identity keypair (wrapped by AndroidKeyStore locally)
 * - Optional PBKDF2-HMAC-SHA256 cloud recovery backup in users/{uid}/vault/backup
 * - ECDH-wrapped circle keys in circles/{cid}/keyEnvelopes/{recipientUid}
 */
class VaultKeyManager private constructor(private val appContext: Context) {

    private val userVaults = ConcurrentHashMap<String, UserVaultKeys>()
    private val circleKeys = ConcurrentHashMap<String, ByteArray>()
    private val backupExistsMap = ConcurrentHashMap<String, Boolean>()

    private fun prefs(uid: String): SharedPreferences =
        appContext.getSharedPreferences("sprintcircle_e2ee_$uid", Context.MODE_PRIVATE)

    private fun circleMapKey(uid: String, circleId: String) = "${uid}::$circleId"

    fun hasUserVault(uid: String): Boolean = userVaults.containsKey(uid)

    fun getVaultKey(uid: String): ByteArray? = userVaults[uid]?.vaultKey

    fun getPublicKeyB64(uid: String): String? = userVaults[uid]?.ecPublicKeyB64

    fun hasRecoveryBackup(uid: String): Boolean = backupExistsMap[uid] ?: false

    fun hasCircleKey(uid: String, circleId: String): Boolean = getCircleKey(uid, circleId) != null

    fun getCircleKey(uid: String, circleId: String): ByteArray? {
        val mem = circleKeys[circleMapKey(uid, circleId)]
        if (mem != null) return mem
        val wrapped = prefs(uid).getString("ck_$circleId", null) ?: return null
        val decoded = ZeroKnowledgeCrypto.unwrapWithDeviceKeystore(wrapped) ?: return null
        if (decoded.size == 32) {
            circleKeys[circleMapKey(uid, circleId)] = decoded
            return decoded
        }
        return null
    }

    fun getCircleKeyVersion(uid: String, circleId: String): Int {
        val stored = prefs(uid).getInt("ck_ver_$circleId", 0)
        return if (stored > 0) stored else if (getCircleKey(uid, circleId) != null) 1 else 0
    }

    private fun saveCircleKey(uid: String, circleId: String, key: ByteArray, version: Int = 1) {
        val safeVer = version.coerceAtLeast(1)
        circleKeys[circleMapKey(uid, circleId)] = key
        prefs(uid).edit()
            .putString("ck_$circleId", ZeroKnowledgeCrypto.wrapWithDeviceKeystore(key))
            .putInt("ck_ver_$circleId", safeVer)
            .commit()
    }

    fun removeCircleKey(uid: String, circleId: String) {
        circleKeys.remove(circleMapKey(uid, circleId))
        prefs(uid).edit()
            .remove("ck_$circleId")
            .remove("ck_ver_$circleId")
            .commit()
    }

    fun isMigrationDone(uid: String): Boolean = prefs(uid).getBoolean("mig_done", false)

    fun markMigrationDone(uid: String) {
        prefs(uid).edit().putBoolean("mig_done", true).commit()
    }

    fun isExtendedMigrationDone(uid: String): Boolean = prefs(uid).getBoolean("mig_ext_done", false)

    fun markExtendedMigrationDone(uid: String) {
        prefs(uid).edit().putBoolean("mig_ext_done", true).commit()
    }

    fun hasGoogleBackupSaved(uid: String): Boolean = prefs(uid).getBoolean("google_pm_saved", false)

    fun markGoogleBackupSaved(uid: String, saved: Boolean = true) {
        prefs(uid).edit().putBoolean("google_pm_saved", saved).commit()
    }

    private suspend fun mirrorToBlockStore(uid: String) {
        val payload = exportRecoveryKey(uid) ?: return
        GoogleVaultBackupHelper.saveToBlockStore(appContext, uid, payload)
    }

    private fun loadLocalUserVault(uid: String): UserVaultKeys? {
        userVaults[uid]?.let { return it }
        val p = prefs(uid)
        val vkWrapped = p.getString("vk", null) ?: return null
        val privWrapped = p.getString("ec_priv", null) ?: return null
        val pubB64 = p.getString("ec_pub", null) ?: return null

        val vk = ZeroKnowledgeCrypto.unwrapWithDeviceKeystore(vkWrapped) ?: return null
        val privBytes = ZeroKnowledgeCrypto.unwrapWithDeviceKeystore(privWrapped) ?: return null
        if (vk.size != 32) return null

        return runCatching {
            val priv = ZeroKnowledgeCrypto.decodePrivateKey(ZeroKnowledgeCrypto.toBase64(privBytes))
            val pub = ZeroKnowledgeCrypto.decodePublicKey(pubB64)
            UserVaultKeys(vk, priv, pub, pubB64).also { userVaults[uid] = it }
        }.getOrNull()
    }

    private fun persistLocalUserVault(uid: String, keys: UserVaultKeys) {
        userVaults[uid] = keys
        val privBytes = keys.ecPrivateKey.encoded
        prefs(uid).edit()
            .putString("vk", ZeroKnowledgeCrypto.wrapWithDeviceKeystore(keys.vaultKey))
            .putString("ec_priv", ZeroKnowledgeCrypto.wrapWithDeviceKeystore(privBytes))
            .putString("ec_pub", keys.ecPublicKeyB64)
            .commit()
    }

    fun hasLocalUserVault(uid: String): Boolean = loadLocalUserVault(uid) != null

    private suspend fun publishUserPublicKeyIfNeeded(db: FirebaseFirestore, uid: String, pubB64: String) {
        runCatching {
            withTimeoutOrNull(4_000L) {
                db.collection("users").document(uid)
                    .set(mapOf("e2eePublicKey" to pubB64), SetOptions.merge())
                    .await()
            }
        }
    }

    suspend fun initializeForUser(
        db: FirebaseFirestore,
        uid: String,
        isOffline: Boolean = false
    ): VaultInitResult {
        val local = loadLocalUserVault(uid)
        // Offline fast path: never block or fail opening an existing local vault
        if (local != null && isOffline) {
            return VaultInitResult(
                ready = true,
                needsPassphraseRestore = false,
                hasRecoveryBackup = backupExistsMap[uid] == true
            )
        }
        val serverBackupSnap = if (isOffline) null else runCatching {
            withTimeoutOrNull(4_000L) {
                db.collection("users").document(uid)
                    .collection("vault").document("backup")
                    .get()
                    .await()
            }
        }.getOrNull()
        val backupExists = serverBackupSnap?.exists() == true &&
            !(serverBackupSnap.getString("cipher") ?: serverBackupSnap.getString("enc")).isNullOrBlank()
        if (serverBackupSnap != null) {
            backupExistsMap[uid] = backupExists
        }

        if (local != null) {
            if (!isOffline) {
                publishUserPublicKeyIfNeeded(db, uid, local.ecPublicKeyB64)
            }
            mirrorToBlockStore(uid)
            return VaultInitResult(
                ready = true,
                needsPassphraseRestore = false,
                hasRecoveryBackup = backupExistsMap[uid] == true
            )
        }

        // Seamless silent restore from Android Block Store (survives reinstalls & device transfers)
        val blockStoreKey = GoogleVaultBackupHelper.restoreFromBlockStore(appContext, uid)
        if (!blockStoreKey.isNullOrBlank() && importRecoveryKey(db, uid, blockStoreKey).isSuccess) {
            return VaultInitResult(
                ready = true,
                needsPassphraseRestore = false,
                hasRecoveryBackup = backupExists
            )
        }

        // Also check whether the user already has encrypted sprints/data in Firestore even without a PIN backup
        val hasExistingCloudSprints = if (!backupExists) {
            runCatching {
                !db.collection("users").document(uid).collection("sprints").limit(1).get().await().isEmpty
            }.getOrDefault(false)
        } else {
            false
        }

        if (backupExists || hasExistingCloudSprints) {
            return VaultInitResult(
                ready = false,
                needsPassphraseRestore = true,
                hasRecoveryBackup = backupExists
            )
        }

        // First-time setup on this account/device: generate fresh zero-knowledge vault keys
        return startFreshLocalVault(db, uid)
    }

    suspend fun startFreshLocalVault(db: FirebaseFirestore, uid: String): VaultInitResult {
        val vk = ZeroKnowledgeCrypto.generateAesKey()
        val kp = ZeroKnowledgeCrypto.generateEcKeyPair()
        val pubB64 = ZeroKnowledgeCrypto.encodePublicKey(kp.public)
        val keys = UserVaultKeys(vk, kp.private, kp.public, pubB64)
        persistLocalUserVault(uid, keys)
        publishUserPublicKeyIfNeeded(db, uid, pubB64)
        mirrorToBlockStore(uid)
        return VaultInitResult(
            ready = true,
            needsPassphraseRestore = false,
            hasRecoveryBackup = backupExistsMap[uid] ?: false
        )
    }

    suspend fun createPassphraseBackup(
        db: FirebaseFirestore,
        uid: String,
        passphrase: String
    ): Result<Unit> = runCatching {
        require(passphrase.length >= 6) { "Use a recovery passphrase of at least 6 characters." }
        val keys = loadLocalUserVault(uid)
            ?: throw IllegalStateException("Vault keys are not initialized yet.")

        val bundle = JSONObject()
            .put("vk", ZeroKnowledgeCrypto.toBase64(keys.vaultKey))
            .put("ecPriv", ZeroKnowledgeCrypto.encodePrivateKey(keys.ecPrivateKey))
            .put("ecPub", keys.ecPublicKeyB64)

        val salt = ZeroKnowledgeCrypto.generateSalt()
        val derivedKey = ZeroKnowledgeCrypto.derivePassphraseKey(passphrase, salt)
        val enc = ZeroKnowledgeCrypto.encryptAesGcm(derivedKey, bundle.toString(), "vault:$uid")

        db.collection("users").document(uid)
            .collection("vault").document("backup")
            .set(
                mapOf(
                    "cipher" to enc,
                    "salt" to ZeroKnowledgeCrypto.toBase64(salt),
                    "iterations" to ZeroKnowledgeCrypto.PBKDF2_ITERATIONS,
                    "kdf" to ZeroKnowledgeCrypto.PBKDF2_ALGORITHM,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            .await()
        backupExistsMap[uid] = true
    }

    suspend fun restoreWithPassphrase(
        db: FirebaseFirestore,
        uid: String,
        passphrase: String
    ): Result<Unit> = runCatching {
        require(passphrase.isNotEmpty()) { "Enter your recovery passphrase." }
        val snap = db.collection("users").document(uid)
            .collection("vault").document("backup")
            .get()
            .await()
        require(snap.exists()) { "No cloud recovery backup was found for this account." }

        val enc = (snap.getString("cipher") ?: snap.getString("enc")).orEmpty()
        val saltB64 = snap.getString("salt").orEmpty()
        val iterations = (snap.getLong("iterations") ?: ZeroKnowledgeCrypto.PBKDF2_ITERATIONS.toLong()).toInt()
        require(enc.isNotBlank() && saltB64.isNotBlank()) { "Recovery backup is incomplete." }

        val salt = ZeroKnowledgeCrypto.fromBase64(saltB64)
        val derivedKey = ZeroKnowledgeCrypto.derivePassphraseKey(passphrase, salt, iterations)
        val plaintext = try {
            ZeroKnowledgeCrypto.decryptAesGcm(derivedKey, enc, "vault:$uid")
        } catch (_: Exception) {
            throw IllegalArgumentException("Incorrect recovery passphrase.")
        }

        val json = JSONObject(plaintext)
        val vk = ZeroKnowledgeCrypto.fromBase64(json.getString("vk"))
        val ecPriv = ZeroKnowledgeCrypto.decodePrivateKey(json.getString("ecPriv"))
        val ecPubB64 = json.getString("ecPub")
        val ecPub = ZeroKnowledgeCrypto.decodePublicKey(ecPubB64)
        require(vk.size == 32) { "Corrupted vault key." }

        persistLocalUserVault(uid, UserVaultKeys(vk, ecPriv, ecPub, ecPubB64))
        publishUserPublicKeyIfNeeded(db, uid, ecPubB64)
        mirrorToBlockStore(uid)
        backupExistsMap[uid] = true
    }

    fun exportRecoveryKey(uid: String): String? {
        val keys = loadLocalUserVault(uid) ?: return null
        val json = JSONObject()
            .put("vk", ZeroKnowledgeCrypto.toBase64(keys.vaultKey))
            .put("ecPriv", ZeroKnowledgeCrypto.encodePrivateKey(keys.ecPrivateKey))
            .put("ecPub", keys.ecPublicKeyB64)
        return "SCKEY1:" + ZeroKnowledgeCrypto.toBase64(json.toString().toByteArray(Charsets.UTF_8))
    }

    suspend fun importRecoveryKey(
        db: FirebaseFirestore,
        uid: String,
        recoveryKey: String
    ): Result<Unit> = runCatching {
        val trimmed = recoveryKey.trim()
        require(trimmed.startsWith("SCKEY1:")) { "Recovery key must start with SCKEY1:" }
        val jsonStr = String(ZeroKnowledgeCrypto.fromBase64(trimmed.removePrefix("SCKEY1:")), Charsets.UTF_8)
        val json = JSONObject(jsonStr)
        val vk = ZeroKnowledgeCrypto.fromBase64(json.getString("vk"))
        val ecPriv = ZeroKnowledgeCrypto.decodePrivateKey(json.getString("ecPriv"))
        val ecPubB64 = json.getString("ecPub")
        val ecPub = ZeroKnowledgeCrypto.decodePublicKey(ecPubB64)
        require(vk.size == 32) { "Invalid recovery key payload." }

        persistLocalUserVault(uid, UserVaultKeys(vk, ecPriv, ecPub, ecPubB64))
        publishUserPublicKeyIfNeeded(db, uid, ecPubB64)
        mirrorToBlockStore(uid)
    }

    fun createCircleKeyForOwner(uid: String, circleId: String): ByteArray {
        val existing = getCircleKey(uid, circleId)
        if (existing != null) return existing
        val key = ZeroKnowledgeCrypto.generateAesKey()
        saveCircleKey(uid, circleId, key, version = 1)
        return key
    }

    /**
     * Synchronizes ECDH key envelopes for [circleId]:
     * 1. Ensures our `e2eePublicKey` is recorded on `circles/{cid}/members/{uid}`.
     * 2. Unwraps `keyEnvelopes/{uid}` if we don't have [circleKey] locally yet OR if a higher key
     *    rotation `version` was published for us.
     * 3. If no envelopes exist and caller is the circle owner, creates [circleKey] and seals envelopes.
     * 4. Whenever caller holds [circleKey], seals envelopes for any member with an `e2eePublicKey`
     *    who is missing an envelope or still holds an older version.
     *
     * Returns true if a previously missing [circleKey] was unlocked OR a rotated key version was adopted.
     */
    suspend fun syncCircleKeyEnvelopes(
        db: FirebaseFirestore,
        uid: String,
        circleId: String,
        circleOwnerUid: String,
        members: List<CircleMember>
    ): Boolean {
        val myKeys = loadLocalUserVault(uid) ?: return false
        val circleRef = db.collection("circles").document(circleId)

        // Ensure member doc publishes our current public key
        val myMember = members.firstOrNull { it.memberUid() == uid }
        if (myMember != null && myMember.e2eePublicKey != myKeys.ecPublicKeyB64) {
            runCatching {
                circleRef.collection("members").document(uid)
                    .update(
                        mapOf(
                            "e2eePublicKey" to myKeys.ecPublicKeyB64,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    .await()
            }.onFailure {
                Log.w(TAG, "Could not publish member public key for $circleId: ${it.message}")
            }
        }

        val hadKeyBefore = getCircleKey(uid, circleId) != null
        var localVer = getCircleKeyVersion(uid, circleId)
        val envelopesRef = circleRef.collection("keyEnvelopes")
        val envSnap = runCatching { envelopesRef.get().await() }
            .onFailure { Log.w(TAG, "Could not read keyEnvelopes for $circleId: ${it.message}") }
            .getOrNull() ?: return false
        val envByRecipient = envSnap.documents.associateBy { it.id }

        // Step A: unwrap my envelope if we have no local key OR server has a newer rotated key version
        var cKey = getCircleKey(uid, circleId)
        var adoptedRotatedKey = false
        val myEnv = envByRecipient[uid]
        val myEnvVer = (myEnv?.getLong("version") ?: 1L).toInt().coerceAtLeast(1)
        if (myEnv != null && (cKey == null || myEnvVer > localVer)) {
            val senderPubB64 = myEnv.getString("senderPublicKey")
            val encPayload = myEnv.getString("encryptedCircleKey") ?: myEnv.getString("enc")
            if (!senderPubB64.isNullOrBlank() && !encPayload.isNullOrBlank()) {
                runCatching {
                    val senderPub = ZeroKnowledgeCrypto.decodePublicKey(senderPubB64)
                    val wrapKey = ZeroKnowledgeCrypto.deriveCircleWrappingKey(
                        myPrivateKey = myKeys.ecPrivateKey,
                        peerPublicKey = senderPub,
                        circleId = circleId
                    )
                    val keyB64 = ZeroKnowledgeCrypto.decryptAesGcm(wrapKey, encPayload, "ck:$circleId:$uid")
                    val decoded = ZeroKnowledgeCrypto.fromBase64(keyB64)
                    if (decoded.size == 32) {
                        saveCircleKey(uid, circleId, decoded, version = myEnvVer)
                        cKey = decoded
                        if (hadKeyBefore && myEnvVer > localVer) {
                            adoptedRotatedKey = true
                        }
                        localVer = myEnvVer
                    }
                }.onFailure {
                    Log.w(TAG, "Could not unwrap keyEnvelope for $circleId; removing stale envelope so peers can re-seal: ${it.message}")
                    // Delete stale envelope encrypted for an older device keypair so an active member re-seals for our current key.
                    runCatching { envelopesRef.document(uid).delete().await() }
                }
            }
        }

        // Step B: legacy circle bootstrap if zero envelopes exist and caller is the owner
        if (cKey == null && envSnap.isEmpty && circleOwnerUid == uid) {
            cKey = createCircleKeyForOwner(uid, circleId)
            localVer = 1
        }

        val activeCircleKey = cKey ?: return false
        val activeVersion = localVer.coerceAtLeast(1)
        val activeCircleKeyB64 = ZeroKnowledgeCrypto.toBase64(activeCircleKey)

        // Step C: seal envelopes for self and any peer member missing an envelope or behind activeVersion
        val batch = db.batch()
        var pendingWrites = 0

        val currentSelfVer = (myEnv?.getLong("version") ?: 0L).toInt()
        if (myEnv == null || currentSelfVer < activeVersion) {
            val selfWrapKey = ZeroKnowledgeCrypto.deriveCircleWrappingKey(
                myPrivateKey = myKeys.ecPrivateKey,
                peerPublicKey = myKeys.ecPublicKey,
                circleId = circleId
            )
            val selfEnc = ZeroKnowledgeCrypto.encryptAesGcm(selfWrapKey, activeCircleKeyB64, "ck:$circleId:$uid")
            batch.set(
                envelopesRef.document(uid),
                mapOf(
                    "recipientUid" to uid,
                    "senderUid" to uid,
                    "senderPublicKey" to myKeys.ecPublicKeyB64,
                    "encryptedCircleKey" to selfEnc,
                    "version" to activeVersion,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            pendingWrites++
        }

        for (member in members) {
            val mUid = member.memberUid()
            if (mUid.isBlank() || mUid == uid) continue
            val existingPeerEnv = envByRecipient[mUid]
            val peerEnvVer = (existingPeerEnv?.getLong("version") ?: 0L).toInt()
            if (existingPeerEnv != null && peerEnvVer >= activeVersion) continue

            val peerPubB64 = member.e2eePublicKey
            if (peerPubB64.isNullOrBlank()) continue

            runCatching {
                val peerPub = ZeroKnowledgeCrypto.decodePublicKey(peerPubB64)
                val wrapKey = ZeroKnowledgeCrypto.deriveCircleWrappingKey(
                    myPrivateKey = myKeys.ecPrivateKey,
                    peerPublicKey = peerPub,
                    circleId = circleId
                )
                val envEnc = ZeroKnowledgeCrypto.encryptAesGcm(wrapKey, activeCircleKeyB64, "ck:$circleId:$mUid")
                batch.set(
                    envelopesRef.document(mUid),
                    mapOf(
                        "recipientUid" to mUid,
                        "senderUid" to uid,
                        "senderPublicKey" to myKeys.ecPublicKeyB64,
                        "encryptedCircleKey" to envEnc,
                        "version" to activeVersion,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                pendingWrites++
            }.onFailure {
                Log.w(TAG, "Could not seal keyEnvelope for $mUid in $circleId: ${it.message}")
            }
        }

        if (pendingWrites > 0) {
            runCatching { batch.commit().await() }
                .onFailure { Log.w(TAG, "Failed to write keyEnvelopes for $circleId: ${it.message}") }
        }

        return !hadKeyBefore || adoptedRotatedKey
    }

    /**
     * Immediately seals the active circle key for a newly approved member so they do not have
     * to wait for another round-trip before decrypting circle content.
     */
    suspend fun sealSingleMemberEnvelope(
        db: FirebaseFirestore,
        senderUid: String,
        circleId: String,
        recipientUid: String,
        recipientPubB64: String?
    ) {
        if (recipientPubB64.isNullOrBlank() || recipientUid.isBlank()) return
        val myKeys = loadLocalUserVault(senderUid) ?: return
        val cKey = getCircleKey(senderUid, circleId) ?: return
        val activeVersion = getCircleKeyVersion(senderUid, circleId).coerceAtLeast(1)

        runCatching {
            val peerPub = ZeroKnowledgeCrypto.decodePublicKey(recipientPubB64)
            val wrapKey = ZeroKnowledgeCrypto.deriveCircleWrappingKey(
                myPrivateKey = myKeys.ecPrivateKey,
                peerPublicKey = peerPub,
                circleId = circleId
            )
            val envEnc = ZeroKnowledgeCrypto.encryptAesGcm(
                key = wrapKey,
                plaintext = ZeroKnowledgeCrypto.toBase64(cKey),
                aad = "ck:$circleId:$recipientUid"
            )
            db.collection("circles").document(circleId)
                .collection("keyEnvelopes").document(recipientUid)
                .set(
                    mapOf(
                        "recipientUid" to recipientUid,
                        "senderUid" to senderUid,
                        "senderPublicKey" to myKeys.ecPublicKeyB64,
                        "encryptedCircleKey" to envEnc,
                        "version" to activeVersion,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
        }.onFailure {
            Log.w(TAG, "Immediate key envelope seal failed for $recipientUid in $circleId: ${it.message}")
        }
    }

    /**
     * Rotates the AES-256 circle key (e.g., when removing a member for forward secrecy),
     * deletes [removedUid]'s envelope, and re-seals envelopes at `version + 1` for all remaining members.
     */
    suspend fun rotateCircleKey(
        db: FirebaseFirestore,
        senderUid: String,
        circleId: String,
        removedUid: String?,
        remainingMembers: List<CircleMember>
    ): Boolean {
        val myKeys = loadLocalUserVault(senderUid) ?: return false
        val envelopesRef = db.collection("circles").document(circleId).collection("keyEnvelopes")

        val serverMaxVer = runCatching {
            envelopesRef.get().await().documents.maxOfOrNull {
                (it.getLong("version") ?: 1L).toInt()
            } ?: 1
        }.getOrDefault(1)
        val nextVer = maxOf(serverMaxVer, getCircleKeyVersion(senderUid, circleId), 1) + 1
        val nextKey = ZeroKnowledgeCrypto.generateAesKey()
        val nextKeyB64 = ZeroKnowledgeCrypto.toBase64(nextKey)

        saveCircleKey(senderUid, circleId, nextKey, version = nextVer)

        val batch = db.batch()
        if (!removedUid.isNullOrBlank()) {
            batch.delete(envelopesRef.document(removedUid))
        }

        // Self envelope at nextVer
        val selfWrap = ZeroKnowledgeCrypto.deriveCircleWrappingKey(
            myPrivateKey = myKeys.ecPrivateKey,
            peerPublicKey = myKeys.ecPublicKey,
            circleId = circleId
        )
        val selfEnc = ZeroKnowledgeCrypto.encryptAesGcm(selfWrap, nextKeyB64, "ck:$circleId:$senderUid")
        batch.set(
            envelopesRef.document(senderUid),
            mapOf(
                "recipientUid" to senderUid,
                "senderUid" to senderUid,
                "senderPublicKey" to myKeys.ecPublicKeyB64,
                "encryptedCircleKey" to selfEnc,
                "version" to nextVer,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )

        remainingMembers
            .filter { it.memberUid().isNotBlank() && it.memberUid() != senderUid && it.memberUid() != removedUid }
            .forEach { member ->
                val mUid = member.memberUid()
                val peerPubB64 = member.e2eePublicKey
                if (!peerPubB64.isNullOrBlank()) {
                    runCatching {
                        val peerPub = ZeroKnowledgeCrypto.decodePublicKey(peerPubB64)
                        val wrapKey = ZeroKnowledgeCrypto.deriveCircleWrappingKey(
                            myPrivateKey = myKeys.ecPrivateKey,
                            peerPublicKey = peerPub,
                            circleId = circleId
                        )
                        val envEnc = ZeroKnowledgeCrypto.encryptAesGcm(wrapKey, nextKeyB64, "ck:$circleId:$mUid")
                        batch.set(
                            envelopesRef.document(mUid),
                            mapOf(
                                "recipientUid" to mUid,
                                "senderUid" to senderUid,
                                "senderPublicKey" to myKeys.ecPublicKeyB64,
                                "encryptedCircleKey" to envEnc,
                                "version" to nextVer,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }.onFailure {
                        Log.w(TAG, "Could not seal rotated key for $mUid in $circleId: ${it.message}")
                    }
                }
            }

        return runCatching {
            batch.commit().await()
            true
        }.onFailure {
            Log.w(TAG, "Failed to commit rotated keyEnvelopes for $circleId: ${it.message}")
        }.getOrDefault(false)
    }

    suspend fun clearBlockStoreBackup(uid: String) {
        GoogleVaultBackupHelper.clearFromBlockStore(appContext, uid)
    }

    fun wipeLocalKeysForDeletedAccount(uid: String) {
        userVaults.remove(uid)
        backupExistsMap.remove(uid)
        val prefix = "${uid}::"
        circleKeys.keys.filter { it.startsWith(prefix) }.forEach { circleKeys.remove(it) }
        prefs(uid).edit().clear().commit()
    }

    companion object {
        @Volatile
        private var instance: VaultKeyManager? = null

        fun getInstance(context: Context): VaultKeyManager {
            return instance ?: synchronized(this) {
                instance ?: VaultKeyManager(context.applicationContext).also { instance = it }
            }
        }
    }
}
