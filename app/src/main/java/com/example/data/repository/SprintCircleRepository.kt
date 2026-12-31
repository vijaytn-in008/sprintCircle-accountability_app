package com.example.data.repository

import android.content.Context
import android.util.Log
import com.example.AppConfig
import com.example.R
import com.example.data.model.AppUpdateInfo
import com.example.data.model.Circle
import com.example.data.model.CircleDefaultSprint
import com.example.data.model.CircleInvite
import com.example.data.model.CircleMember
import com.example.data.model.CircleRole
import com.example.data.model.DefaultSprintHabitTemplate
import com.example.data.model.HabitPrivacy
import com.example.data.model.HabitType
import com.example.data.model.JoinRequest
import com.example.data.model.ParsedTrackerImport
import com.example.data.model.PersonalDay
import com.example.data.model.PersonalHabit
import com.example.data.model.PersonalSprint
import com.example.data.model.PublishedDay
import com.example.data.model.PublishedHabit
import com.example.data.model.PublishedReflection
import com.example.data.model.PublishedSummary
import com.example.data.model.ShareMode
import com.example.data.model.SprintDateUtils
import com.example.data.model.SprintStatsCalculator
import com.example.data.model.UserProfile
import com.example.data.local.GuestCoreSnapshot
import com.example.firebase.FirestoreErrorHandler
import com.example.firebase.OperationType
import com.example.security.EncryptedPayloadCodec
import com.example.security.GoogleVaultBackupHelper
import com.example.security.VaultInitResult
import com.example.security.VaultKeyManager
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.firestoreSettings
import com.google.firebase.firestore.persistentCacheSettings
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.tasks.await
import java.security.SecureRandom
import java.util.Date
import java.util.concurrent.TimeUnit

private const val TAG = "SprintCircleRepo"

sealed class JoinCircleResult {
    data class Joined(val circleId: String, val circleName: String) : JoinCircleResult()
    data class PendingApproval(
        val circleId: String,
        val circleName: String,
        val alreadyPending: Boolean = false
    ) : JoinCircleResult()
}

class SprintCircleRepository(context: Context) {

    private val auth: FirebaseAuth = FirebaseAuth.getInstance()

    // Always bind to the named Firestore database from firebase_applet_config.xml
    private val db: FirebaseFirestore =
        FirebaseFirestore.getInstance(context.getString(R.string.firestore_database_id)).apply {
            firestoreSettings = firestoreSettings {
                setLocalCacheSettings(persistentCacheSettings {})
            }
        }

    private val secureRandom = SecureRandom()
    val vaultManager: VaultKeyManager = VaultKeyManager.getInstance(context)

    /**
     * Retries Firestore SnapshotListeners that hit transient PERMISSION_DENIED during
     * circle creation, invite join, or admin approval batch commits before settling on fallback.
     */
    private fun <T> Flow<T>.retryOnTransientPermissionDenied(
        label: String,
        fallbackValue: T? = null
    ): Flow<T> = this
        .retryWhen { cause, attempt ->
            val permDenied = cause is FirebaseFirestoreException &&
                cause.code == FirebaseFirestoreException.Code.PERMISSION_DENIED
            if (permDenied && attempt < 4) {
                Log.d(TAG, "$label transient PERMISSION_DENIED; retrying (${attempt + 1}/4)")
                delay(1_200L * (attempt + 1))
                true
            } else {
                false
            }
        }
        .catch { err ->
            Log.w(TAG, "$label error: ${err.message}")
            if (fallbackValue != null) {
                emit(fallbackValue)
            }
        }

    val currentUser: FirebaseUser?
        get() = auth.currentUser

    // =========================================================================
    // 1. AUTH & PRIVATE USER PROFILE (users/{uid})
    // =========================================================================

    fun observeAuthState(): Flow<FirebaseUser?> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            trySend(firebaseAuth.currentUser)
        }
        auth.addAuthStateListener(listener)
        awaitClose { auth.removeAuthStateListener(listener) }
    }

    suspend fun ensureUserProfile(user: FirebaseUser, isOffline: Boolean = false): UserProfile {
        val ref = db.collection("users").document(user.uid)
        val initialName = (user.displayName ?: "").trim().ifBlank { "Member" }.take(60)
        val photo = user.photoUrl?.toString()?.take(500)
        val fallbackProfile = UserProfile(
            uid = user.uid,
            displayName = initialName,
            photoUrl = photo,
            avatarColor = "#FF2E88",
            onboardingCompleted = vaultManager.hasLocalUserVault(user.uid),
            createdAt = Timestamp.now(),
            updatedAt = Timestamp.now()
        )

        // Check persistent Firestore cache first so offline launches are instant
        val cachedSnap = runCatching { ref.get(Source.CACHE).await() }.getOrNull()
        val cachedProfile = if (cachedSnap != null && cachedSnap.exists()) {
            cachedSnap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        } else null

        if (isOffline) {
            return cachedProfile ?: fallbackProfile
        }

        val snap = runCatching {
            withTimeoutOrNull(4_000L) { ref.get().await() }
        }.getOrNull()

        if (snap == null) {
            // Network timeout / unreachable: never block or sign out an authenticated user
            return cachedProfile ?: fallbackProfile
        }
        if (snap.exists()) {
            return snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: cachedProfile ?: fallbackProfile
        }

        val payload = mapOf<String, Any?>(
            "displayName" to initialName,
            "photoUrl" to photo,
            "avatarColor" to "#FF2E88",
            "onboardingCompleted" to false,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null }

        // Queue profile creation; never hang forever if connection drops mid-login
        runCatching {
            withTimeoutOrNull(4_000L) { ref.set(payload).await() }
        }

        return cachedProfile ?: fallbackProfile.copy(onboardingCompleted = false)
    }

    fun observeUserProfile(uid: String): Flow<UserProfile?> = callbackFlow {
        val reg = db.collection("users").document(uid)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    Log.w(TAG, "observeUserProfile error: ${error.message}")
                    return@addSnapshotListener
                }
                val profile = snap?.toObject(
                    UserProfile::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
                trySend(profile)
            }
        awaitClose { reg.remove() }
    }

    suspend fun updateUserProfile(
        uid: String,
        displayName: String,
        avatarColor: String,
        onboardingCompleted: Boolean? = null,
        circleIdsToSync: List<String> = emptyList()
    ) {
        val cleanName = displayName.trim().ifBlank { "Member" }.take(60)
        val updates = mutableMapOf<String, Any>(
            "displayName" to cleanName,
            "avatarColor" to avatarColor,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (onboardingCompleted != null) {
            updates["onboardingCompleted"] = onboardingCompleted
        }
        try {
            db.collection("users").document(uid).update(updates).await()
            // Sync display profile into every circle membership doc
            circleIdsToSync.forEach { cid ->
                runCatching {
                    db.collection("circles").document(cid)
                        .collection("members").document(uid)
                        .update(
                            mapOf(
                                "displayName" to cleanName,
                                "avatarColor" to avatarColor,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                }
            }
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.UPDATE, "users/$uid")
        }
    }

    suspend fun ensureVaultInitialized(uid: String, isOffline: Boolean = false): VaultInitResult =
        vaultManager.initializeForUser(db, uid, isOffline)

    fun hasLocalVault(uid: String): Boolean = vaultManager.hasLocalUserVault(uid)

    suspend fun createVaultBackup(uid: String, passphrase: String): Result<Unit> =
        vaultManager.createPassphraseBackup(db, uid, passphrase)

    suspend fun restoreVaultWithPassphrase(uid: String, passphrase: String): Result<Unit> =
        vaultManager.restoreWithPassphrase(db, uid, passphrase)

    suspend fun startFreshLocalVault(uid: String): VaultInitResult =
        vaultManager.startFreshLocalVault(db, uid)

    fun exportRecoveryKey(uid: String): String? =
        vaultManager.exportRecoveryKey(uid)

    suspend fun importRecoveryKey(uid: String, recoveryKey: String): Result<Unit> =
        vaultManager.importRecoveryKey(db, uid, recoveryKey)

    fun hasGoogleBackupSaved(uid: String): Boolean =
        vaultManager.hasGoogleBackupSaved(uid)

    suspend fun saveVaultToGooglePasswordManager(
        activityContext: Context,
        uid: String,
        accountLabel: String
    ): Result<Unit> {
        val key = vaultManager.exportRecoveryKey(uid)
            ?: return Result.failure(IllegalStateException("Encryption vault is not unlocked yet."))
        return GoogleVaultBackupHelper.saveToGooglePasswordManager(activityContext, accountLabel, key)
            .onSuccess { vaultManager.markGoogleBackupSaved(uid, true) }
    }

    suspend fun restoreVaultFromGooglePasswordManager(
        activityContext: Context,
        uid: String
    ): Result<Unit> {
        val keyResult = GoogleVaultBackupHelper.restoreFromGooglePasswordManager(activityContext)
        val key = keyResult.getOrElse { return Result.failure(it) }
        return vaultManager.importRecoveryKey(db, uid, key)
            .onSuccess { vaultManager.markGoogleBackupSaved(uid, true) }
    }

    suspend fun migrateGuestCoreDataToCloud(uid: String, snapshot: GuestCoreSnapshot): Boolean {
        val vk = vaultManager.getVaultKey(uid) ?: return false

        // Preserve custom guest name, avatar color, and onboarding status if user set up Guest mode
        runCatching {
            val userRef = db.collection("users").document(uid)
            val snap = userRef.get().await()
            val cloudOnboarded = snap.getBoolean("onboardingCompleted") ?: false
            val guestProfile = snapshot.profile
            val updates = mutableMapOf<String, Any>()
            if (!cloudOnboarded && guestProfile.onboardingCompleted) {
                updates["onboardingCompleted"] = true
            }
            if (guestProfile.displayName.isNotBlank() && guestProfile.displayName != "Guest" && !cloudOnboarded) {
                updates["displayName"] = guestProfile.displayName.take(60)
                updates["avatarColor"] = guestProfile.avatarColor
            }
            if (updates.isNotEmpty()) {
                updates["updatedAt"] = FieldValue.serverTimestamp()
                userRef.update(updates).await()
            }
        }

        val sprintsCol = db.collection("users").document(uid).collection("sprints")
        val existingSprints = runCatching {
            sprintsCol.get().await().documents.mapNotNull {
                it.toObject(PersonalSprint::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }.map { EncryptedPayloadCodec.decryptSprint(uid, vk, it) }
        }.getOrDefault(emptyList())

        for (guestSprint in snapshot.sprints) {
            val guestHabits = snapshot.habitsBySprint[guestSprint.id].orEmpty()
            val guestDays = snapshot.daysBySprint[guestSprint.id].orEmpty()
            if (guestHabits.isEmpty() && guestDays.isEmpty() && snapshot.sprints.size <= 1) continue

            val matchedSprint = existingSprints.firstOrNull {
                it.startDate == guestSprint.startDate && it.endDate == guestSprint.endDate
            }
            val targetSprint = matchedSprint ?: createPersonalSprint(
                uid = uid,
                title = guestSprint.title,
                startDate = guestSprint.startDate,
                endDate = guestSprint.endDate,
                copyFromSprintId = null
            )

            val targetRef = sprintsCol.document(targetSprint.id)
            val cloudHabits = runCatching {
                targetRef.collection("habits").get().await().documents
                    .mapNotNull { it.toObject(PersonalHabit::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                    .map { EncryptedPayloadCodec.decryptHabit(uid, vk, it) }
            }.getOrDefault(emptyList())

            val habitIdMap = mutableMapOf<String, String>()
            val existingByName = cloudHabits.associateBy { it.name.trim().lowercase() }
            var nextOrder = (cloudHabits.maxOfOrNull { it.order } ?: -1) + 1

            for (gh in guestHabits.sortedBy { it.order }) {
                val match = existingByName[gh.name.trim().lowercase()]
                if (match != null) {
                    habitIdMap[gh.id] = match.id
                } else {
                    val created = addPersonalHabit(
                        uid = uid,
                        sprintId = targetSprint.id,
                        name = gh.name,
                        type = gh.habitType(),
                        identity = gh.identity,
                        target = gh.target,
                        order = nextOrder++,
                        privacy = gh.habitPrivacy(),
                        visibleToUids = gh.visibleToUids,
                        category = gh.category,
                        repeatType = gh.repeatType,
                        repeatDays = gh.repeatDays,
                        linkedGoalId = gh.linkedGoalId,
                        identityPillarId = gh.identityPillarId,
                        reminders = gh.reminders
                    )
                    habitIdMap[gh.id] = created.id
                }
            }

            if (guestDays.isNotEmpty()) {
                val cloudDays = runCatching {
                    targetRef.collection("days").get().await().documents
                        .mapNotNull { it.toObject(PersonalDay::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                        .map { EncryptedPayloadCodec.decryptPersonalDay(uid, vk, it) }
                        .associateBy { it.date.ifBlank { it.id } }
                }.getOrDefault(emptyMap())

                for ((date, gd) in guestDays) {
                    val mappedDone = gd.doneHabitIds.mapNotNull { habitIdMap[it] }
                    val prev = cloudDays[date]
                    val merged = PersonalDay(
                        id = date,
                        date = date,
                        doneHabitIds = ((prev?.doneHabitIds ?: emptyList()) + mappedDone).distinct().take(100),
                        freshness = gd.freshness ?: prev?.freshness,
                        dayRating = gd.dayRating ?: prev?.dayRating,
                        win = prev?.win?.takeIf { it.isNotBlank() } ?: gd.win,
                        moodTag = prev?.moodTag?.takeIf { it.isNotBlank() } ?: gd.moodTag,
                        focusMinutes = gd.focusMinutes ?: prev?.focusMinutes,
                        sleepHours = gd.sleepHours ?: prev?.sleepHours,
                        blocker = prev?.blocker?.takeIf { it.isNotBlank() } ?: gd.blocker,
                        tomorrowFocus = prev?.tomorrowFocus?.takeIf { it.isNotBlank() } ?: gd.tomorrowFocus
                    )
                    savePersonalDay(uid, targetSprint.id, merged)
                }
            }
        }
        return true
    }

    suspend fun syncCircleKeyEnvelopes(
        uid: String,
        circleId: String,
        circleOwnerUid: String,
        members: List<CircleMember>
    ): Boolean = vaultManager.syncCircleKeyEnvelopes(db, uid, circleId, circleOwnerUid, members)

    data class CircleEnvelopeSnapshot(
        val exists: Boolean,
        val version: Int
    )

    fun hasCircleKey(uid: String, circleId: String): Boolean =
        vaultManager.hasCircleKey(uid, circleId)

    fun getLocalCircleKeyVersion(uid: String, circleId: String): Int =
        vaultManager.getCircleKeyVersion(uid, circleId)

    fun observeMyCircleKeyEnvelope(circleId: String, uid: String): Flow<CircleEnvelopeSnapshot> = callbackFlow {
        val reg = db.collection("circles").document(circleId)
            .collection("keyEnvelopes").document(uid)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    if (error.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                        close(error)
                    } else {
                        Log.w(TAG, "observeMyCircleKeyEnvelope($circleId) error: ${error.message}")
                    }
                    return@addSnapshotListener
                }
                val hasEnvelope = snap != null && snap.exists() &&
                    !snap.getString("senderPublicKey").isNullOrBlank() &&
                    !(snap.getString("encryptedCircleKey") ?: snap.getString("enc")).isNullOrBlank()
                val version = if (hasEnvelope) {
                    (snap?.getLong("version") ?: 1L).toInt().coerceAtLeast(1)
                } else 0
                trySend(CircleEnvelopeSnapshot(exists = hasEnvelope, version = version))
            }
        awaitClose { reg.remove() }
    }.retryOnTransientPermissionDenied("observeMyCircleKeyEnvelope($circleId)")

    // =========================================================================
    // 2. PERSONAL SPRINTS, HABITS & DAYS (users/{uid}/sprints/...)
    // =========================================================================

    fun observePersonalSprints(uid: String): Flow<List<PersonalSprint>> = callbackFlow {
        val reg = db.collection("users").document(uid)
            .collection("sprints")
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    Log.w(TAG, "observePersonalSprints error: ${error.message}")
                    return@addSnapshotListener
                }
                val vk = vaultManager.getVaultKey(uid)
                val list = snap?.documents?.mapNotNull {
                    it.toObject(PersonalSprint::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }?.map { EncryptedPayloadCodec.decryptSprint(uid, vk, it) }
                    ?.sortedByDescending { it.startDate }
                    .orEmpty()
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    suspend fun ensureDefaultPersonalSprint(uid: String): PersonalSprint {
        val col = db.collection("users").document(uid).collection("sprints")
        val existing = col.get().await()
        val vk = vaultManager.getVaultKey(uid)
        val first = existing.documents.mapNotNull {
            it.toObject(PersonalSprint::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }.map { EncryptedPayloadCodec.decryptSprint(uid, vk, it) }
            .maxByOrNull { it.startDate }
        if (first != null) return first

        return createPersonalSprint(
            uid = uid,
            title = AppConfig.DEFAULT_SPRINT_TITLE,
            startDate = AppConfig.DEFAULT_SPRINT_START,
            endDate = AppConfig.DEFAULT_SPRINT_END,
            copyFromSprintId = null
        )
    }

    suspend fun createPersonalSprint(
        uid: String,
        title: String,
        startDate: String,
        endDate: String,
        copyFromSprintId: String? = null,
        starterTemplates: List<DefaultSprintHabitTemplate> = emptyList()
    ): PersonalSprint {
        val vk = vaultManager.getVaultKey(uid)
            ?: throw IllegalStateException("Unlock or restore your encryption vault before creating a sprint.")
        val sprintsCol = db.collection("users").document(uid).collection("sprints")
        val existingSprints = runCatching {
            sprintsCol.get().await().documents.mapNotNull {
                it.toObject(PersonalSprint::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }.map { EncryptedPayloadCodec.decryptSprint(uid, vk, it) }
        }.getOrDefault(emptyList())
        if (existingSprints.any { it.startDate == startDate && it.endDate == endDate }) {
            throw IllegalStateException("A sprint for $startDate – $endDate already exists.")
        }

        val sprintRef = sprintsCol.document()
        val cleanTitle = title.trim().ifBlank { AppConfig.DEFAULT_SPRINT_TITLE }.take(80)
        val sprintModel = PersonalSprint(
            id = sprintRef.id,
            title = cleanTitle,
            startDate = startDate,
            endDate = endDate,
            createdAt = Timestamp.now(),
            updatedAt = Timestamp.now()
        )
        val sprintEnc = EncryptedPayloadCodec.encryptSprint(uid, vk, sprintModel)
        val payload = mapOf(
            "title" to "•",
            "startDate" to "1970-01-01",
            "endDate" to "1970-01-01",
            "enc" to sprintEnc,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        try {
            sprintRef.set(payload).await()
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(
                e, OperationType.CREATE, "users/$uid/sprints/${sprintRef.id}"
            )
        }

        if (starterTemplates.isNotEmpty()) {
            val batch = db.batch()
            starterTemplates.take(30).forEachIndexed { idx, tpl ->
                val cleanHabitName = tpl.name.trim().take(100)
                if (cleanHabitName.isNotBlank()) {
                    val newRef = sprintRef.collection("habits").document()
                    val habitModel = PersonalHabit(
                        id = newRef.id,
                        name = cleanHabitName,
                        type = tpl.habitType().name,
                        identity = tpl.identity.trim().take(80),
                        target = tpl.target.trim().take(40),
                        order = idx,
                        archived = false,
                        privacy = HabitPrivacy.SHARED.name,
                        sharedLocked = true
                    )
                    val habitEnc = EncryptedPayloadCodec.encryptHabit(uid, vk, habitModel)
                    batch.set(
                        newRef,
                        mapOf(
                            "name" to "•",
                            "type" to HabitType.TO_PURSUE.name,
                            "identity" to "",
                            "target" to "",
                            "order" to 0,
                            "archived" to false,
                            "privacy" to HabitPrivacy.SHARED.name,
                            "sharedLocked" to true,
                            "enc" to habitEnc,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }
            try {
                batch.commit().await()
            } catch (e: Exception) {
                FirestoreErrorHandler.handleFirestoreError(
                    e, OperationType.WRITE, "users/$uid/sprints/${sprintRef.id}/habits"
                )
            }
        } else if (!copyFromSprintId.isNullOrBlank()) {
            val prevHabits = db.collection("users").document(uid)
                .collection("sprints").document(copyFromSprintId)
                .collection("habits")
                .get().await()
                .documents
                .mapNotNull { it.toObject(PersonalHabit::class.java) }
                .map { EncryptedPayloadCodec.decryptHabit(uid, vk, it) }
                .filter { !it.archived }
                .sortedBy { it.order }

            if (prevHabits.isNotEmpty()) {
                val batch = db.batch()
                prevHabits.forEachIndexed { idx, habit ->
                    val newRef = sprintRef.collection("habits").document()
                    val effectivePrivacy = if (habit.sharedLocked) HabitPrivacy.SHARED.name else habit.privacy
                    val copiedModel = PersonalHabit(
                        id = newRef.id,
                        name = habit.name.take(100),
                        type = habit.type,
                        identity = habit.identity.take(80),
                        target = habit.target.take(40),
                        order = idx,
                        archived = false,
                        privacy = effectivePrivacy,
                        visibleToUids = if (effectivePrivacy == HabitPrivacy.SELECTED.name) habit.visibleToUids else emptyList(),
                        sharedLocked = habit.sharedLocked
                    )
                    val habitEnc = EncryptedPayloadCodec.encryptHabit(uid, vk, copiedModel)
                    batch.set(
                        newRef,
                        mapOf(
                            "name" to "•",
                            "type" to HabitType.TO_PURSUE.name,
                            "identity" to "",
                            "target" to "",
                            "order" to 0,
                            "archived" to false,
                            "privacy" to if (habit.sharedLocked) HabitPrivacy.SHARED.name else HabitPrivacy.PRIVATE.name,
                            "sharedLocked" to habit.sharedLocked,
                            "enc" to habitEnc,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                try {
                    batch.commit().await()
                } catch (e: Exception) {
                    FirestoreErrorHandler.handleFirestoreError(
                        e, OperationType.WRITE, "users/$uid/sprints/${sprintRef.id}/habits"
                    )
                }
            }
        }

        return sprintModel.copy(enc = sprintEnc)
    }

    suspend fun deletePersonalSprint(uid: String, sprintId: String) {
        val sprintRef = db.collection("users").document(uid)
            .collection("sprints").document(sprintId)
        try {
            val habitDocs = sprintRef.collection("habits").get().await().documents
            habitDocs.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { batch.delete(it.reference) }
                batch.commit().await()
            }
            val dayDocs = sprintRef.collection("days").get().await().documents
            dayDocs.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { batch.delete(it.reference) }
                batch.commit().await()
            }
            sprintRef.delete().await()
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(
                e, OperationType.DELETE, "users/$uid/sprints/$sprintId"
            )
        }
    }

    fun observePersonalHabits(uid: String, sprintId: String): Flow<List<PersonalHabit>> = callbackFlow {
        val reg = db.collection("users").document(uid)
            .collection("sprints").document(sprintId)
            .collection("habits")
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    Log.w(TAG, "observePersonalHabits error: ${error.message}")
                    return@addSnapshotListener
                }
                val vk = vaultManager.getVaultKey(uid)
                val list = snap?.documents?.mapNotNull {
                    it.toObject(PersonalHabit::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }?.map { EncryptedPayloadCodec.decryptHabit(uid, vk, it) }
                    ?.sortedWith(compareBy<PersonalHabit> { it.order }.thenBy { it.createdAt?.seconds ?: 0L })
                    .orEmpty()
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    suspend fun addPersonalHabit(
        uid: String,
        sprintId: String,
        name: String,
        type: HabitType,
        identity: String,
        target: String,
        order: Int,
        privacy: HabitPrivacy,
        sharedLocked: Boolean = false,
        visibleToUids: List<String> = emptyList(),
        category: String = "",
        repeatType: String = com.example.data.model.RepeatType.EVERYDAY.name,
        repeatDays: List<Int> = emptyList(),
        linkedGoalId: String = "",
        identityPillarId: String = "",
        reminders: com.example.data.model.ItemReminderConfig? = null
    ): PersonalHabit {
        val vk = vaultManager.getVaultKey(uid)
            ?: throw IllegalStateException("Unlock or restore your encryption vault first.")
        val ref = db.collection("users").document(uid)
            .collection("sprints").document(sprintId)
            .collection("habits").document()
        val cleanName = name.trim().take(100)
        val effectivePrivacy = if (sharedLocked) HabitPrivacy.SHARED else privacy
        val effectiveVisible = if (effectivePrivacy == HabitPrivacy.SELECTED) visibleToUids.distinct() else emptyList()
        val habitModel = PersonalHabit(
            id = ref.id,
            name = cleanName,
            type = type.name,
            identity = identity.trim().take(80),
            target = target.trim().take(40),
            order = order.coerceAtLeast(0),
            archived = false,
            privacy = effectivePrivacy.name,
            visibleToUids = effectiveVisible,
            sharedLocked = sharedLocked,
            category = category.trim().take(40),
            repeatType = repeatType,
            repeatDays = repeatDays.filter { it in 1..7 }.distinct().sorted(),
            linkedGoalId = linkedGoalId.trim(),
            identityPillarId = identityPillarId.trim(),
            reminders = reminders
        )
        val enc = EncryptedPayloadCodec.encryptHabit(uid, vk, habitModel)
        val payload = mapOf(
            "name" to "•",
            "type" to HabitType.TO_PURSUE.name,
            "identity" to "",
            "target" to "",
            "order" to 0,
            "archived" to false,
            "privacy" to if (sharedLocked) HabitPrivacy.SHARED.name else HabitPrivacy.PRIVATE.name,
            "sharedLocked" to sharedLocked,
            "enc" to enc,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        try {
            ref.set(payload).await()
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(
                e, OperationType.CREATE, "users/$uid/sprints/$sprintId/habits/${ref.id}"
            )
        }
        return habitModel.copy(enc = enc)
    }

    suspend fun updatePersonalHabit(
        uid: String,
        sprintId: String,
        habitId: String,
        name: String,
        type: HabitType,
        identity: String,
        target: String,
        privacy: HabitPrivacy,
        visibleToUids: List<String> = emptyList(),
        category: String = "",
        repeatType: String = com.example.data.model.RepeatType.EVERYDAY.name,
        repeatDays: List<Int> = emptyList(),
        linkedGoalId: String? = null,
        identityPillarId: String? = null,
        reminders: com.example.data.model.ItemReminderConfig? = null
    ) {
        val vk = vaultManager.getVaultKey(uid)
            ?: throw IllegalStateException("Unlock or restore your encryption vault first.")
        val ref = db.collection("users").document(uid)
            .collection("sprints").document(sprintId)
            .collection("habits").document(habitId)
        try {
            val snap = ref.get().await()
            val existing = snap.toObject(PersonalHabit::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?.let { EncryptedPayloadCodec.decryptHabit(uid, vk, it) }
                ?: PersonalHabit(id = habitId)
            val effectivePrivacy = if (existing.sharedLocked) HabitPrivacy.SHARED else privacy
            val effectiveVisible = if (effectivePrivacy == HabitPrivacy.SELECTED) visibleToUids.distinct() else emptyList()
            val updated = existing.copy(
                name = name.trim().take(100),
                type = type.name,
                identity = identity.trim().take(80),
                target = target.trim().take(40),
                privacy = effectivePrivacy.name,
                visibleToUids = effectiveVisible,
                category = category.trim().take(40),
                repeatType = repeatType,
                repeatDays = repeatDays.filter { it in 1..7 }.distinct().sorted(),
                linkedGoalId = linkedGoalId ?: existing.linkedGoalId,
                identityPillarId = identityPillarId ?: existing.identityPillarId,
                reminders = reminders ?: existing.reminders
            )
            val enc = EncryptedPayloadCodec.encryptHabit(uid, vk, updated)
            ref.update(
                mapOf(
                    "name" to "•",
                    "type" to HabitType.TO_PURSUE.name,
                    "identity" to "",
                    "target" to "",
                    "privacy" to if (existing.sharedLocked) HabitPrivacy.SHARED.name else HabitPrivacy.PRIVATE.name,
                    "enc" to enc,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(
                e, OperationType.UPDATE, "users/$uid/sprints/$sprintId/habits/$habitId"
            )
        }
    }

    suspend fun updatePersonalHabitPrivacy(
        uid: String,
        sprintId: String,
        habitId: String,
        privacy: HabitPrivacy,
        visibleToUids: List<String> = emptyList()
    ) {
        val vk = vaultManager.getVaultKey(uid)
            ?: throw IllegalStateException("Unlock or restore your encryption vault first.")
        val ref = db.collection("users").document(uid)
            .collection("sprints").document(sprintId)
            .collection("habits").document(habitId)
        try {
            val snap = ref.get().await()
            val existing = snap.toObject(PersonalHabit::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?.let { EncryptedPayloadCodec.decryptHabit(uid, vk, it) }
                ?: PersonalHabit(id = habitId)
            val effectivePrivacy = if (existing.sharedLocked) HabitPrivacy.SHARED else privacy
            val effectiveVisible = if (effectivePrivacy == HabitPrivacy.SELECTED) visibleToUids.distinct() else emptyList()
            val updated = existing.copy(
                privacy = effectivePrivacy.name,
                visibleToUids = effectiveVisible
            )
            val enc = EncryptedPayloadCodec.encryptHabit(uid, vk, updated)
            ref.update(
                mapOf(
                    "privacy" to if (existing.sharedLocked) HabitPrivacy.SHARED.name else HabitPrivacy.PRIVATE.name,
                    "enc" to enc,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(
                e, OperationType.UPDATE, "users/$uid/sprints/$sprintId/habits/$habitId"
            )
        }
    }

    suspend fun archivePersonalHabit(uid: String, sprintId: String, habitId: String, archived: Boolean) {
        val vk = vaultManager.getVaultKey(uid)
            ?: throw IllegalStateException("Unlock or restore your encryption vault first.")
        val ref = db.collection("users").document(uid)
            .collection("sprints").document(sprintId)
            .collection("habits").document(habitId)
        try {
            val snap = ref.get().await()
            val existing = snap.toObject(PersonalHabit::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?.let { EncryptedPayloadCodec.decryptHabit(uid, vk, it) }
                ?: PersonalHabit(id = habitId)
            val updated = existing.copy(archived = archived)
            val enc = EncryptedPayloadCodec.encryptHabit(uid, vk, updated)
            ref.update(
                mapOf(
                    "archived" to false,
                    "enc" to enc,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(
                e, OperationType.UPDATE, "users/$uid/sprints/$sprintId/habits/$habitId"
            )
        }
    }

    suspend fun deletePersonalHabit(uid: String, sprintId: String, habitId: String) {
        val ref = db.collection("users").document(uid)
            .collection("sprints").document(sprintId)
            .collection("habits").document(habitId)
        try {
            ref.delete().await()
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(
                e, OperationType.DELETE, "users/$uid/sprints/$sprintId/habits/$habitId"
            )
        }
    }

    fun observePersonalDays(uid: String, sprintId: String): Flow<Map<String, PersonalDay>> = callbackFlow {
        val reg = db.collection("users").document(uid)
            .collection("sprints").document(sprintId)
            .collection("days")
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    Log.w(TAG, "observePersonalDays error: ${error.message}")
                    return@addSnapshotListener
                }
                val vk = vaultManager.getVaultKey(uid)
                val map = snap?.documents?.mapNotNull { doc ->
                    doc.toObject(PersonalDay::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }?.map { EncryptedPayloadCodec.decryptPersonalDay(uid, vk, it) }
                    ?.associateBy { it.date.ifBlank { it.id } }
                    .orEmpty()
                trySend(map)
            }
        awaitClose { reg.remove() }
    }

    suspend fun savePersonalDay(
        uid: String,
        sprintId: String,
        day: PersonalDay
    ) {
        val vk = vaultManager.getVaultKey(uid)
            ?: throw IllegalStateException("Unlock or restore your encryption vault first.")
        val ref = db.collection("users").document(uid)
            .collection("sprints").document(sprintId)
            .collection("days").document(day.date)
        val cleanDay = day.copy(
            doneHabitIds = day.doneHabitIds.distinct().take(100),
            freshness = day.freshness?.coerceIn(1, 10),
            dayRating = day.dayRating?.coerceIn(1, 10),
            win = day.win.take(300),
            moodTag = day.moodTag.take(40),
            focusMinutes = day.focusMinutes?.coerceIn(0, 720),
            sleepHours = day.sleepHours?.coerceIn(0.0, 24.0),
            blocker = day.blocker.take(200),
            tomorrowFocus = day.tomorrowFocus.take(200)
        )
        val enc = EncryptedPayloadCodec.encryptPersonalDay(uid, vk, cleanDay)
        val payload = mapOf<String, Any>(
            "date" to cleanDay.date,
            "doneHabitIds" to emptyList<String>(),
            "win" to "",
            "enc" to enc,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        try {
            ref.set(payload).await()
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(
                e, OperationType.WRITE, "users/$uid/sprints/$sprintId/days/${day.date}"
            )
        }
    }

    suspend fun importParsedTrackerAsPersonalSprint(
        uid: String,
        parsed: ParsedTrackerImport,
        targetSprintId: String? = null
    ): PersonalSprint {
        val vk = vaultManager.getVaultKey(uid)
            ?: throw IllegalStateException("Unlock or restore your encryption vault first.")
        val includedHabits = parsed.habits.filter { it.included && it.name.isNotBlank() }

        if (parsed.addToActiveSprint && !targetSprintId.isNullOrBlank()) {
            val sprintRef = db.collection("users").document(uid)
                .collection("sprints").document(targetSprintId)
            val existingSprint = sprintRef.get().await()
                .toObject(PersonalSprint::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?.let { EncryptedPayloadCodec.decryptSprint(uid, vk, it) }
                ?: throw IllegalStateException("Active sprint no longer exists.")

            val existingHabits = sprintRef.collection("habits").get().await().documents
                .mapNotNull { it.toObject(PersonalHabit::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .map { EncryptedPayloadCodec.decryptHabit(uid, vk, it) }
            val nameToId = existingHabits.associate { it.name.trim().lowercase() to it.id }.toMutableMap()
            var nextOrder = (existingHabits.maxOfOrNull { it.order } ?: -1) + 1

            val existingDays = sprintRef.collection("days").get().await().documents
                .mapNotNull { it.toObject(PersonalDay::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .map { EncryptedPayloadCodec.decryptPersonalDay(uid, vk, it) }
                .associateBy { it.date.ifBlank { it.id } }

            val batch = db.batch()
            includedHabits.forEach { draft ->
                val lower = draft.name.trim().lowercase()
                if (lower !in nameToId) {
                    val habitRef = sprintRef.collection("habits").document()
                    nameToId[lower] = habitRef.id
                    val model = PersonalHabit(
                        id = habitRef.id,
                        name = draft.name.trim().take(100),
                        type = draft.type.name,
                        identity = draft.identity.trim().take(80),
                        target = draft.target.trim().take(40),
                        order = nextOrder++,
                        archived = false,
                        privacy = draft.privacy.name,
                        visibleToUids = if (draft.privacy == HabitPrivacy.SELECTED) draft.visibleToUids.distinct() else emptyList(),
                        sharedLocked = false
                    )
                    val enc = EncryptedPayloadCodec.encryptHabit(uid, vk, model)
                    batch.set(
                        habitRef,
                        mapOf(
                            "name" to "•",
                            "type" to HabitType.TO_PURSUE.name,
                            "identity" to "",
                            "target" to "",
                            "order" to 0,
                            "archived" to false,
                            "privacy" to HabitPrivacy.PRIVATE.name,
                            "sharedLocked" to false,
                            "enc" to enc,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }

            parsed.days.forEach { dayDraft ->
                if (SprintDateUtils.parseOrNull(dayDraft.date) == null) return@forEach
                val newDoneIds = dayDraft.doneHabitNames.mapNotNull { n -> nameToId[n.trim().lowercase()] }
                if (newDoneIds.isEmpty() && dayDraft.freshness == null && dayDraft.dayRating == null && dayDraft.win.isBlank()) {
                    return@forEach
                }
                val prev = existingDays[dayDraft.date]
                val mergedDay = PersonalDay(
                    id = dayDraft.date,
                    date = dayDraft.date,
                    doneHabitIds = ((prev?.doneHabitIds ?: emptyList()) + newDoneIds).distinct().take(100),
                    freshness = dayDraft.freshness?.coerceIn(1, 10) ?: prev?.freshness,
                    dayRating = dayDraft.dayRating?.coerceIn(1, 10) ?: prev?.dayRating,
                    win = dayDraft.win.trim().take(300).ifBlank { prev?.win.orEmpty() }
                )
                val enc = EncryptedPayloadCodec.encryptPersonalDay(uid, vk, mergedDay)
                batch.set(
                    sprintRef.collection("days").document(dayDraft.date),
                    mapOf(
                        "date" to dayDraft.date,
                        "doneHabitIds" to emptyList<String>(),
                        "win" to "",
                        "enc" to enc,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            try {
                batch.commit().await()
            } catch (e: Exception) {
                FirestoreErrorHandler.handleFirestoreError(
                    e, OperationType.WRITE, "users/$uid/sprints/$targetSprintId"
                )
            }
            return existingSprint
        }

        val sprintRef = db.collection("users").document(uid).collection("sprints").document()
        val cleanTitle = parsed.sprintTitle.trim().ifBlank { AppConfig.DEFAULT_SPRINT_TITLE }.take(80)
        val sprintModel = PersonalSprint(
            id = sprintRef.id,
            title = cleanTitle,
            startDate = parsed.startDate,
            endDate = parsed.endDate,
            createdAt = Timestamp.now(),
            updatedAt = Timestamp.now()
        )
        val sprintEnc = EncryptedPayloadCodec.encryptSprint(uid, vk, sprintModel)

        val batch = db.batch()
        batch.set(
            sprintRef,
            mapOf(
                "title" to "•",
                "startDate" to "1970-01-01",
                "endDate" to "1970-01-01",
                "enc" to sprintEnc,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )

        val nameToId = mutableMapOf<String, String>()
        includedHabits.forEachIndexed { idx, draft ->
            val habitRef = sprintRef.collection("habits").document()
            nameToId[draft.name.trim().lowercase()] = habitRef.id
            val model = PersonalHabit(
                id = habitRef.id,
                name = draft.name.trim().take(100),
                type = draft.type.name,
                identity = draft.identity.trim().take(80),
                target = draft.target.trim().take(40),
                order = idx,
                archived = false,
                privacy = draft.privacy.name,
                visibleToUids = if (draft.privacy == HabitPrivacy.SELECTED) draft.visibleToUids.distinct() else emptyList(),
                sharedLocked = false
            )
            val habitEnc = EncryptedPayloadCodec.encryptHabit(uid, vk, model)
            batch.set(
                habitRef,
                mapOf(
                    "name" to "•",
                    "type" to HabitType.TO_PURSUE.name,
                    "identity" to "",
                    "target" to "",
                    "order" to 0,
                    "archived" to false,
                    "privacy" to HabitPrivacy.PRIVATE.name,
                    "sharedLocked" to false,
                    "enc" to habitEnc,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        }

        parsed.days.forEach { dayDraft ->
            if (SprintDateUtils.parseOrNull(dayDraft.date) == null) return@forEach
            val doneIds = dayDraft.doneHabitNames.mapNotNull { n ->
                nameToId[n.trim().lowercase()]
            }.distinct()
            if (doneIds.isEmpty() && dayDraft.freshness == null && dayDraft.dayRating == null && dayDraft.win.isBlank()) {
                return@forEach
            }
            val dayRef = sprintRef.collection("days").document(dayDraft.date)
            val dayModel = PersonalDay(
                id = dayDraft.date,
                date = dayDraft.date,
                doneHabitIds = doneIds,
                freshness = dayDraft.freshness?.coerceIn(1, 10),
                dayRating = dayDraft.dayRating?.coerceIn(1, 10),
                win = dayDraft.win.trim().take(300)
            )
            val dayEnc = EncryptedPayloadCodec.encryptPersonalDay(uid, vk, dayModel)
            batch.set(
                dayRef,
                mapOf(
                    "date" to dayDraft.date,
                    "doneHabitIds" to emptyList<String>(),
                    "win" to "",
                    "enc" to dayEnc,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        }

        try {
            batch.commit().await()
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(
                e, OperationType.WRITE, "users/$uid/sprints/${sprintRef.id}"
            )
        }

        return sprintModel.copy(enc = sprintEnc)
    }

    suspend fun migrateLegacyPlaintextIfNeeded(uid: String) {
        if (vaultManager.isMigrationDone(uid)) return
        val vk = vaultManager.getVaultKey(uid) ?: return

        runCatching {
            val sprintsSnap = db.collection("users").document(uid).collection("sprints").get().await()
            val pendingWrites = mutableListOf<Pair<com.google.firebase.firestore.DocumentReference, Map<String, Any>>>()

            for (sDoc in sprintsSnap.documents) {
                val sprint = sDoc.toObject(PersonalSprint::class.java)
                if (sprint != null && sprint.enc.isNullOrBlank()) {
                    val enc = EncryptedPayloadCodec.encryptSprint(uid, vk, sprint)
                    pendingWrites.add(
                        sDoc.reference to mapOf(
                            "title" to "•",
                            "startDate" to "1970-01-01",
                            "endDate" to "1970-01-01",
                            "enc" to enc,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }

                val habitsSnap = sDoc.reference.collection("habits").get().await()
                for (hDoc in habitsSnap.documents) {
                    val habit = hDoc.toObject(PersonalHabit::class.java)
                    if (habit != null && habit.enc.isNullOrBlank()) {
                        val enc = EncryptedPayloadCodec.encryptHabit(uid, vk, habit)
                        pendingWrites.add(
                            hDoc.reference to mapOf(
                                "name" to "•",
                                "type" to HabitType.TO_PURSUE.name,
                                "identity" to "",
                                "target" to "",
                                "order" to 0,
                                "archived" to false,
                                "privacy" to if (habit.sharedLocked) HabitPrivacy.SHARED.name else HabitPrivacy.PRIVATE.name,
                                "sharedLocked" to habit.sharedLocked,
                                "enc" to enc,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                }

                val daysSnap = sDoc.reference.collection("days").get().await()
                for (dDoc in daysSnap.documents) {
                    val day = dDoc.toObject(PersonalDay::class.java)
                    if (day != null && day.enc.isNullOrBlank()) {
                        val enc = EncryptedPayloadCodec.encryptPersonalDay(uid, vk, day)
                        pendingWrites.add(
                            dDoc.reference to mapOf(
                                "date" to day.date.ifBlank { dDoc.id },
                                "doneHabitIds" to emptyList<String>(),
                                "win" to "",
                                "enc" to enc,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                }
            }

            pendingWrites.chunked(350).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { (ref, map) -> batch.set(ref, map, com.google.firebase.firestore.SetOptions.merge()) }
                batch.commit().await()
            }
            vaultManager.markMigrationDone(uid)
        }.onFailure {
            Log.w(TAG, "Legacy plaintext migration deferred: ${it.message}")
        }
    }

    // =========================================================================
    // 3. MULTI-CIRCLE MANAGEMENT, ROLES, INVITES & JOIN REQUESTS
    // =========================================================================

    fun observeMyCircles(uid: String): Flow<List<Circle>> = callbackFlow {
        val reg = db.collection("circles")
            .whereArrayContains("memberUids", uid)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    Log.w(TAG, "observeMyCircles error: ${error.message}")
                    return@addSnapshotListener
                }
                val list = snap?.documents?.mapNotNull {
                    it.toObject(Circle::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }?.sortedByDescending { it.createdAt?.seconds ?: 0L }.orEmpty()
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    fun observeCircleMembers(circleId: String): Flow<List<CircleMember>> = callbackFlow {
        val reg = db.collection("circles").document(circleId)
            .collection("members")
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    if (error.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                        close(error)
                    } else {
                        Log.w(TAG, "observeCircleMembers error: ${error.message}")
                    }
                    return@addSnapshotListener
                }
                val list = snap?.documents?.mapNotNull {
                    it.toObject(CircleMember::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }?.sortedWith(
                    compareBy<CircleMember> {
                        when (it.circleRole()) {
                            CircleRole.OWNER -> 0
                            CircleRole.ADMIN -> 1
                            CircleRole.MEMBER -> 2
                        }
                    }.thenBy { it.displayName.lowercase() }
                ).orEmpty()
                trySend(list)
            }
        awaitClose { reg.remove() }
    }.retryOnTransientPermissionDenied("observeCircleMembers($circleId)")

    fun observeJoinRequests(circleId: String): Flow<List<JoinRequest>> = callbackFlow {
        val reg = db.collection("circles").document(circleId)
            .collection("joinRequests")
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    if (error.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                        close(error)
                    } else {
                        Log.w(TAG, "observeJoinRequests error: ${error.message}")
                    }
                    return@addSnapshotListener
                }
                val list = snap?.documents?.mapNotNull {
                    it.toObject(JoinRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }?.sortedByDescending { it.createdAt?.seconds ?: 0L }.orEmpty()
                trySend(list)
            }
        awaitClose { reg.remove() }
    }.retryOnTransientPermissionDenied("observeJoinRequests($circleId)", emptyList())

    fun observeCircleInvites(circleId: String): Flow<List<CircleInvite>> = callbackFlow {
        val reg = db.collection("circles").document(circleId)
            .collection("invites")
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    if (error.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                        close(error)
                    } else {
                        Log.w(TAG, "observeCircleInvites error: ${error.message}")
                    }
                    return@addSnapshotListener
                }
                val list = snap?.documents?.mapNotNull {
                    it.toObject(CircleInvite::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }?.sortedByDescending { it.createdAt?.seconds ?: 0L }.orEmpty()
                trySend(list)
            }
        awaitClose { reg.remove() }
    }.retryOnTransientPermissionDenied("observeCircleInvites($circleId)", emptyList())

    suspend fun fetchLiveInviteUses(codes: List<String>): Map<String, CircleInvite> {
        val result = mutableMapOf<String, CircleInvite>()
        codes.forEach { code ->
            runCatching {
                val snap = db.collection("invites").document(code).get().await()
                val inv = snap.toObject(CircleInvite::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                if (inv != null) result[code] = inv
            }
        }
        return result
    }

    suspend fun createCircle(
        profile: UserProfile,
        circleName: String,
        currentCircles: List<Circle>
    ): Circle {
        val ownedCount = currentCircles.count { it.ownerUid == profile.uid }
        if (ownedCount >= AppConfig.MAX_CREATED_CIRCLES) {
            throw IllegalStateException("You can create up to ${AppConfig.MAX_CREATED_CIRCLES} circles.")
        }
        if (currentCircles.size >= AppConfig.MAX_JOINED_CIRCLES) {
            throw IllegalStateException("You can belong to up to ${AppConfig.MAX_JOINED_CIRCLES} circles.")
        }

        val cleanName = circleName.trim().ifBlank { "My Circle" }.take(60)
        val circleRef = db.collection("circles").document()
        val memberRef = circleRef.collection("members").document(profile.uid)

        val myPubKey = profile.e2eePublicKey ?: vaultManager.getPublicKeyB64(profile.uid)
        vaultManager.createCircleKeyForOwner(profile.uid, circleRef.id)

        val batch = db.batch()
        batch.set(
            circleRef,
            mapOf(
                "name" to cleanName,
                "ownerUid" to profile.uid,
                "adminUids" to emptyList<String>(),
                "memberUids" to listOf(profile.uid),
                "requireApproval" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        batch.set(
            memberRef,
            mapOf<String, Any?>(
                "uid" to profile.uid,
                "displayName" to profile.displayName.ifBlank { "Member" }.take(60),
                "photoUrl" to profile.photoUrl,
                "avatarColor" to profile.avatarColor,
                "role" to CircleRole.OWNER.name,
                "sharingConfigured" to false,
                "shareProgress" to ShareMode.ALL.name,
                "shareProgressWith" to emptyList<String>(),
                "shareReflections" to ShareMode.NONE.name,
                "shareReflectionsWith" to emptyList<String>(),
                "e2eePublicKey" to myPubKey,
                "joinedAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
        )

        try {
            batch.commit().await()
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.CREATE, "circles/${circleRef.id}")
        }

        // Seal owner's keyEnvelope and create an initial invite
        runCatching {
            vaultManager.syncCircleKeyEnvelopes(
                db = db,
                uid = profile.uid,
                circleId = circleRef.id,
                circleOwnerUid = profile.uid,
                members = listOf(
                    CircleMember(
                        id = profile.uid,
                        uid = profile.uid,
                        displayName = profile.displayName.ifBlank { "Member" },
                        e2eePublicKey = myPubKey
                    )
                )
            )
        }
        runCatching {
            createInvite(
                circleId = circleRef.id,
                circleName = cleanName,
                createdByUid = profile.uid,
                maxUses = AppConfig.DEFAULT_INVITE_MAX_USES
            )
        }

        return Circle(
            id = circleRef.id,
            name = cleanName,
            ownerUid = profile.uid,
            adminUids = emptyList(),
            memberUids = listOf(profile.uid),
            requireApproval = false,
            createdAt = Timestamp.now(),
            updatedAt = Timestamp.now()
        )
    }

    suspend fun createInvite(
        circleId: String,
        circleName: String,
        createdByUid: String,
        maxUses: Int = AppConfig.DEFAULT_INVITE_MAX_USES
    ): CircleInvite {
        val safeMaxUses = maxUses.coerceIn(1, AppConfig.MAX_INVITE_USES)
        val code = generateUniqueInviteCode()
        val expiresAt = Timestamp(
            Date(System.currentTimeMillis() + TimeUnit.DAYS.toMillis(AppConfig.INVITE_EXPIRY_DAYS))
        )
        val payload = mapOf(
            "circleId" to circleId,
            "circleName" to circleName.take(60),
            "createdBy" to createdByUid,
            "expiresAt" to expiresAt,
            "maxUses" to safeMaxUses,
            "uses" to 0,
            "revoked" to false,
            "createdAt" to FieldValue.serverTimestamp()
        )
        val batch = db.batch()
        batch.set(db.collection("invites").document(code), payload)
        batch.set(db.collection("circles").document(circleId).collection("invites").document(code), payload)
        try {
            batch.commit().await()
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.CREATE, "invites/$code")
        }
        return CircleInvite(
            code = code,
            circleId = circleId,
            circleName = circleName,
            createdBy = createdByUid,
            expiresAt = expiresAt,
            maxUses = safeMaxUses,
            uses = 0,
            revoked = false,
            createdAt = Timestamp.now()
        )
    }

    suspend fun revokeInvite(circleId: String, code: String) {
        val batch = db.batch()
        batch.update(db.collection("invites").document(code), mapOf("revoked" to true))
        batch.update(
            db.collection("circles").document(circleId).collection("invites").document(code),
            mapOf("revoked" to true)
        )
        try {
            batch.commit().await()
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.UPDATE, "invites/$code")
        }
    }

    suspend fun joinCircleByCode(
        profile: UserProfile,
        rawCode: String,
        currentCircles: List<Circle>
    ): JoinCircleResult {
        if (currentCircles.size >= AppConfig.MAX_JOINED_CIRCLES) {
            throw IllegalStateException("You can belong to up to ${AppConfig.MAX_JOINED_CIRCLES} circles.")
        }
        val code = AppConfig.sanitizeInviteCodeInput(rawCode)
        if (code.isEmpty()) {
            throw IllegalArgumentException("Please enter a 6-character invite code.")
        }
        if (code.length != AppConfig.INVITE_CODE_LENGTH) {
            throw IllegalArgumentException("Invite codes must be ${AppConfig.INVITE_CODE_LENGTH} characters long.")
        }
        val lookalikes = AppConfig.findLookalikeChars(code)
        if (lookalikes.isNotEmpty()) {
            throw IllegalArgumentException(
                "Invite codes never contain ${lookalikes.sorted().joinToString(", ")}. Double-check the code sent to you."
            )
        }
        if (!AppConfig.isValidInviteCodeFormat(code)) {
            throw IllegalArgumentException("Please enter a valid 6-character invite code (letters and numbers only).")
        }

        val inviteSnap = try {
            db.collection("invites").document(code).get().await()
        } catch (e: FirebaseFirestoreException) {
            if (e.code == FirebaseFirestoreException.Code.UNAVAILABLE) {
                throw IllegalStateException("You're offline right now. Connect to the internet and try the code again.")
            }
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.GET, "invites/$code")
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.GET, "invites/$code")
        }
        if (!inviteSnap.exists()) {
            throw IllegalArgumentException("Invite code '$code' wasn't found. Ask a circle admin to share a fresh code.")
        }
        val invite = inviteSnap.toObject(CircleInvite::class.java)
            ?: throw IllegalArgumentException("That invite code looks invalid. Ask a circle admin for a fresh code.")

        if (invite.revoked) {
            throw IllegalStateException("Invite code '$code' for '${invite.circleName}' was turned off by an admin. Ask them for a new code.")
        }
        if (invite.isExpired()) {
            throw IllegalStateException("Invite code '$code' for '${invite.circleName}' has expired. Ask a circle admin for a fresh code.")
        }
        if (invite.isExhausted()) {
            throw IllegalStateException(
                "Invite code '$code' has already reached its ${invite.maxUses}-person limit. Ask an admin of '${invite.circleName}' for a new code."
            )
        }
        if (currentCircles.any { it.id == invite.circleId }) {
            throw IllegalStateException("You're already a member of '${invite.circleName}'!")
        }

        val circleRef = db.collection("circles").document(invite.circleId)
        val memberRef = circleRef.collection("members").document(profile.uid)
        val inviteRef = db.collection("invites").document(code)

        val myPubKey = profile.e2eePublicKey ?: vaultManager.getPublicKeyB64(profile.uid)
        val memberPayload = mapOf<String, Any?>(
            "uid" to profile.uid,
            "displayName" to profile.displayName.ifBlank { "Member" }.take(60),
            "photoUrl" to profile.photoUrl,
            "avatarColor" to profile.avatarColor,
            "role" to CircleRole.MEMBER.name,
            "sharingConfigured" to false,
            "shareProgress" to ShareMode.ALL.name,
            "shareProgressWith" to emptyList<String>(),
            "shareReflections" to ShareMode.NONE.name,
            "shareReflectionsWith" to emptyList<String>(),
            "e2eePublicKey" to myPubKey,
            "joinedAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null }

        // Attempt atomic direct join (succeeds when requireApproval == false and circle has capacity)
        val directBatch = db.batch()
        directBatch.update(inviteRef, mapOf("uses" to FieldValue.increment(1L)))
        directBatch.update(
            circleRef,
            mapOf(
                "memberUids" to FieldValue.arrayUnion(profile.uid),
                "lastJoinCode" to code,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        directBatch.set(memberRef, memberPayload)

        try {
            directBatch.commit().await()
            return JoinCircleResult.Joined(invite.circleId, invite.circleName)
        } catch (e: FirebaseFirestoreException) {
            if (e.code == FirebaseFirestoreException.Code.UNAVAILABLE) {
                throw IllegalStateException("Couldn't reach the server — check your internet connection and try again.")
            }
            if (e.code != FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                FirestoreErrorHandler.handleFirestoreError(e, OperationType.WRITE, "circles/${invite.circleId}")
            }
            // Check if already a member
            val alreadyMember = runCatching { circleRef.get().await().exists() }.getOrDefault(false)
            if (alreadyMember) {
                throw IllegalStateException("You're already a member of '${invite.circleName}'!")
            }

            // Check if a pending join request already exists (joinRequests allows get by requester, update is false)
            val reqRef = circleRef.collection("joinRequests").document(profile.uid)
            val alreadyPending = runCatching { reqRef.get().await().exists() }.getOrDefault(false)
            if (alreadyPending) {
                return JoinCircleResult.PendingApproval(
                    circleId = invite.circleId,
                    circleName = invite.circleName,
                    alreadyPending = true
                )
            }

            // Circle either requires admin approval or hit capacity; submit a joinRequest with requester's E2EE public key
            val requestPayload = mapOf<String, Any?>(
                "uid" to profile.uid,
                "displayName" to profile.displayName.ifBlank { "Member" }.take(60),
                "photoUrl" to profile.photoUrl,
                "avatarColor" to profile.avatarColor,
                "inviteCode" to code,
                "e2eePublicKey" to myPubKey,
                "createdAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            try {
                reqRef.set(requestPayload).await()
                return JoinCircleResult.PendingApproval(invite.circleId, invite.circleName)
            } catch (reqEx: FirebaseFirestoreException) {
                if (reqEx.code == FirebaseFirestoreException.Code.UNAVAILABLE) {
                    throw IllegalStateException("Couldn't send your join request — check your internet connection and try again.")
                }
                throw IllegalStateException(
                    "Couldn't join '${invite.circleName}'. It may have reached the ${AppConfig.MAX_CIRCLE_MEMBERS}-member limit or the invite code was just updated."
                )
            } catch (reqEx: Exception) {
                throw IllegalStateException(
                    "Couldn't join '${invite.circleName}'. It may have reached the ${AppConfig.MAX_CIRCLE_MEMBERS}-member limit or the invite code was just updated."
                )
            }
        }
    }

    suspend fun approveJoinRequest(circleId: String, request: JoinRequest, approverUid: String) {
        val circleRef = db.collection("circles").document(circleId)
        val memberRef = circleRef.collection("members").document(request.uid)
        val reqRef = circleRef.collection("joinRequests").document(request.uid)

        val memberPayload = mapOf<String, Any?>(
            "uid" to request.uid,
            "displayName" to request.displayName.ifBlank { "Member" }.take(60),
            "photoUrl" to request.photoUrl,
            "avatarColor" to request.avatarColor,
            "role" to CircleRole.MEMBER.name,
            "sharingConfigured" to false,
            "shareProgress" to ShareMode.ALL.name,
            "shareProgressWith" to emptyList<String>(),
            "shareReflections" to ShareMode.NONE.name,
            "shareReflectionsWith" to emptyList<String>(),
            "e2eePublicKey" to request.e2eePublicKey,
            "joinedAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null }

        // Check if invite is still valid & unconsumed to atomically count 1 use
        val inviteRef = db.collection("invites").document(request.inviteCode)
        val shouldConsumeInvite = runCatching {
            val inv = inviteRef.get().await().toObject(CircleInvite::class.java)
            inv != null && inv.isActive()
        }.getOrDefault(false)

        val batch = db.batch()
        if (shouldConsumeInvite) {
            batch.update(inviteRef, mapOf("uses" to FieldValue.increment(1L)))
        }
        batch.update(
            circleRef,
            mapOf(
                "memberUids" to FieldValue.arrayUnion(request.uid),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        batch.set(memberRef, memberPayload)
        batch.delete(reqRef)

        try {
            batch.commit().await()
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.WRITE, "circles/$circleId/joinRequests/${request.uid}")
        }

        // Immediately seal the circle encryption key for the newly approved member (zero round-trip delay)
        vaultManager.sealSingleMemberEnvelope(
            db = db,
            senderUid = approverUid,
            circleId = circleId,
            recipientUid = request.uid,
            recipientPubB64 = request.e2eePublicKey
        )
    }

    suspend fun declineJoinRequest(circleId: String, requestUid: String) {
        try {
            db.collection("circles").document(circleId)
                .collection("joinRequests").document(requestUid)
                .delete().await()
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.DELETE, "circles/$circleId/joinRequests/$requestUid")
        }
    }

    suspend fun updateCircleSettings(circleId: String, name: String, requireApproval: Boolean) {
        try {
            db.collection("circles").document(circleId).update(
                mapOf(
                    "name" to name.trim().ifBlank { "My Circle" }.take(60),
                    "requireApproval" to requireApproval,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.UPDATE, "circles/$circleId")
        }
    }

    suspend fun updateMySharingSettings(
        circleId: String,
        uid: String,
        shareProgress: ShareMode,
        shareProgressWith: List<String>,
        shareReflections: ShareMode,
        shareReflectionsWith: List<String>
    ) {
        try {
            db.collection("circles").document(circleId)
                .collection("members").document(uid)
                .update(
                    mapOf(
                        "sharingConfigured" to true,
                        "shareProgress" to shareProgress.name,
                        "shareProgressWith" to if (shareProgress == ShareMode.SELECTED) shareProgressWith.distinct().take(50) else emptyList(),
                        "shareReflections" to shareReflections.name,
                        "shareReflectionsWith" to if (shareReflections == ShareMode.SELECTED) shareReflectionsWith.distinct().take(50) else emptyList(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(
                e, OperationType.UPDATE, "circles/$circleId/members/$uid"
            )
        }
    }

    suspend fun promoteToAdmin(circleId: String, targetUid: String) {
        val circleRef = db.collection("circles").document(circleId)
        val batch = db.batch()
        batch.update(
            circleRef,
            mapOf(
                "adminUids" to FieldValue.arrayUnion(targetUid),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        batch.update(
            circleRef.collection("members").document(targetUid),
            mapOf("role" to CircleRole.ADMIN.name, "updatedAt" to FieldValue.serverTimestamp())
        )
        try {
            batch.commit().await()
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.UPDATE, "circles/$circleId/members/$targetUid")
        }
    }

    suspend fun demoteAdmin(circleId: String, targetUid: String) {
        val circleRef = db.collection("circles").document(circleId)
        val batch = db.batch()
        batch.update(
            circleRef,
            mapOf(
                "adminUids" to FieldValue.arrayRemove(targetUid),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        batch.update(
            circleRef.collection("members").document(targetUid),
            mapOf("role" to CircleRole.MEMBER.name, "updatedAt" to FieldValue.serverTimestamp())
        )
        try {
            batch.commit().await()
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.UPDATE, "circles/$circleId/members/$targetUid")
        }
    }

    suspend fun transferOwnership(circleId: String, currentOwnerUid: String, newOwnerUid: String) {
        val circleRef = db.collection("circles").document(circleId)
        val snap = circleRef.get().await()
        val circle = snap.toObject(Circle::class.java)
            ?: throw IllegalStateException("Circle not found.")
        val updatedAdmins = (circle.adminUids - newOwnerUid + currentOwnerUid).distinct()

        val batch = db.batch()
        batch.update(
            circleRef,
            mapOf(
                "ownerUid" to newOwnerUid,
                "adminUids" to updatedAdmins,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        batch.update(
            circleRef.collection("members").document(newOwnerUid),
            mapOf("role" to CircleRole.OWNER.name, "updatedAt" to FieldValue.serverTimestamp())
        )
        batch.update(
            circleRef.collection("members").document(currentOwnerUid),
            mapOf("role" to CircleRole.ADMIN.name, "updatedAt" to FieldValue.serverTimestamp())
        )
        try {
            batch.commit().await()
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.UPDATE, "circles/$circleId")
        }
    }

    suspend fun removeMember(
        circleId: String,
        targetUid: String,
        callerUid: String,
        callerIsOwner: Boolean,
        remainingMembers: List<CircleMember>
    ): Boolean {
        val circleRef = db.collection("circles").document(circleId)
        val batch = db.batch()
        if (callerIsOwner) {
            batch.update(
                circleRef,
                mapOf(
                    "memberUids" to FieldValue.arrayRemove(targetUid),
                    "adminUids" to FieldValue.arrayRemove(targetUid),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        } else {
            // Action B for Admins strictly allows only ['memberUids', 'updatedAt']
            batch.update(
                circleRef,
                mapOf(
                    "memberUids" to FieldValue.arrayRemove(targetUid),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        }
        batch.delete(circleRef.collection("members").document(targetUid))
        try {
            batch.commit().await()
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.DELETE, "circles/$circleId/members/$targetUid")
        }
        // Best-effort cleanup of target's summary doc (already unreadable once removed from members)
        runCatching {
            circleRef.collection("published").document(targetUid).delete().await()
        }
        // Forward secrecy: revoke removed member's key envelope and rotate circle AES-256 key
        return vaultManager.rotateCircleKey(
            db = db,
            senderUid = callerUid,
            circleId = circleId,
            removedUid = targetUid,
            remainingMembers = remainingMembers
        )
    }

    suspend fun leaveCircle(circleId: String, uid: String) {
        // 1. Delete own published docs & keyEnvelope WHILE still a member (so list + delete pass rules)
        deleteAllPublishedFromCircle(circleId, uid)
        runCatching {
            db.collection("circles").document(circleId)
                .collection("keyEnvelopes").document(uid)
                .delete().await()
        }

        // 2. Remove self from circle & members subcollection atomically
        val circleRef = db.collection("circles").document(circleId)
        val batch = db.batch()
        batch.update(
            circleRef,
            mapOf(
                "memberUids" to FieldValue.arrayRemove(uid),
                "adminUids" to FieldValue.arrayRemove(uid),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        batch.delete(circleRef.collection("members").document(uid))
        try {
            batch.commit().await()
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.UPDATE, "circles/$circleId")
        }
        vaultManager.removeCircleKey(uid, circleId)
    }

    suspend fun deleteCircleAsOwner(circleId: String, ownerUid: String) {
        val circleRef = db.collection("circles").document(circleId)
        // 1. Clean up owner's own published data
        deleteAllPublishedFromCircle(circleId, ownerUid)

        // 2. Revoke and remove circle invites
        runCatching {
            val invDocs = circleRef.collection("invites").get().await().documents
            invDocs.forEach { doc ->
                runCatching { db.collection("invites").document(doc.id).delete().await() }
                runCatching { doc.reference.delete().await() }
            }
        }

        // 3. Delete pending join requests
        runCatching {
            val reqDocs = circleRef.collection("joinRequests").get().await().documents
            reqDocs.forEach { doc -> runCatching { doc.reference.delete().await() } }
        }

        // 4. Delete all other members first, then owner's own member doc
        runCatching {
            val memberDocs = circleRef.collection("members").get().await().documents
            memberDocs.filter { it.id != ownerUid }.forEach { doc ->
                runCatching { circleRef.collection("published").document(doc.id).delete().await() }
                runCatching { doc.reference.delete().await() }
            }
            circleRef.collection("members").document(ownerUid).delete().await()
        }

        // 4b. Delete circle settings (defaultSprint), keyEnvelopes, and todos if present
        runCatching {
            circleRef.collection("settings").document("defaultSprint").delete().await()
        }
        runCatching {
            circleRef.collection("keyEnvelopes").get().await().documents.forEach {
                runCatching { it.reference.delete().await() }
            }
        }
        runCatching {
            circleRef.collection("todos").get().await().documents.forEach {
                runCatching { it.reference.delete().await() }
            }
        }
        runCatching {
            circleRef.collection("interactions").get().await().documents.forEach {
                runCatching { it.reference.delete().await() }
            }
        }

        // 5. Delete the circle document itself
        try {
            circleRef.delete().await()
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.DELETE, "circles/$circleId")
        }
    }

    // =========================================================================
    // 3B. CIRCLE DEFAULT SPRINT TEMPLATE (circles/{cid}/settings/defaultSprint)
    // =========================================================================

    fun observeCircleDefaultSprint(circleId: String): Flow<CircleDefaultSprint?> = callbackFlow {
        val reg = db.collection("circles").document(circleId)
            .collection("settings").document("defaultSprint")
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    if (error.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                        close(error)
                    } else {
                        Log.w(TAG, "observeCircleDefaultSprint error: ${error.message}")
                        trySend(null)
                    }
                    return@addSnapshotListener
                }
                val uid = auth.currentUser?.uid.orEmpty()
                val cKey = if (uid.isNotBlank()) vaultManager.getCircleKey(uid, circleId) else null
                val tpl = if (snap != null && snap.exists()) {
                    snap.toObject(
                        CircleDefaultSprint::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )?.let { EncryptedPayloadCodec.decryptCircleDefaultSprint(circleId, cKey, it) }
                } else null
                trySend(tpl)
            }
        awaitClose { reg.remove() }
    }.retryOnTransientPermissionDenied("observeCircleDefaultSprint($circleId)", null)

    suspend fun getCircleDefaultSprintOnce(circleId: String): CircleDefaultSprint? {
        return runCatching {
            val snap = db.collection("circles").document(circleId)
                .collection("settings").document("defaultSprint")
                .get().await()
            val uid = auth.currentUser?.uid.orEmpty()
            val cKey = if (uid.isNotBlank()) vaultManager.getCircleKey(uid, circleId) else null
            if (snap.exists()) {
                snap.toObject(CircleDefaultSprint::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?.let { EncryptedPayloadCodec.decryptCircleDefaultSprint(circleId, cKey, it) }
            } else null
        }.getOrNull()
    }

    suspend fun saveCircleDefaultSprint(
        circleId: String,
        adminUid: String,
        title: String,
        sprintType: String,
        durationDays: Int,
        habits: List<DefaultSprintHabitTemplate>
    ): CircleDefaultSprint {
        val cKey = vaultManager.getCircleKey(adminUid, circleId)
            ?: throw IllegalStateException("Syncing circle encryption key — please try again in a moment.")
        val cleanTitle = title.trim().ifBlank { "Circle Sprint" }.take(80)
        val cleanType = sprintType.trim().ifBlank { "${durationDays.coerceIn(1, 90)}-Day Sprint" }.take(40)
        val cleanDays = durationDays.coerceIn(1, 90)
        val cleanHabits = habits
            .filter { it.name.trim().isNotBlank() }
            .take(30)
            .map {
                DefaultSprintHabitTemplate(
                    name = it.name.trim().take(100),
                    type = it.habitType().name,
                    identity = it.identity.trim().take(80),
                    target = it.target.trim().take(40)
                )
            }
        if (cleanHabits.isEmpty()) {
            throw IllegalArgumentException("Add at least one starter habit for the circle default sprint.")
        }

        val model = CircleDefaultSprint(
            id = "defaultSprint",
            title = cleanTitle,
            sprintType = cleanType,
            durationDays = cleanDays,
            habits = cleanHabits,
            updatedBy = adminUid,
            updatedAt = Timestamp.now()
        )
        val enc = EncryptedPayloadCodec.encryptCircleDefaultSprint(circleId, cKey, model)
        val payload = mapOf(
            "title" to "•",
            "sprintType" to "Encrypted",
            "durationDays" to 14,
            "habits" to listOf(
                mapOf(
                    "name" to "•",
                    "type" to HabitType.TO_PURSUE.name,
                    "identity" to "",
                    "target" to ""
                )
            ),
            "updatedBy" to adminUid,
            "enc" to enc,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        try {
            db.collection("circles").document(circleId)
                .collection("settings").document("defaultSprint")
                .set(payload).await()
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(
                e, OperationType.WRITE, "circles/$circleId/settings/defaultSprint"
            )
        }
        return model.copy(enc = enc)
    }

    suspend fun clearCircleDefaultSprint(circleId: String) {
        try {
            db.collection("circles").document(circleId)
                .collection("settings").document("defaultSprint")
                .delete().await()
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(
                e, OperationType.DELETE, "circles/$circleId/settings/defaultSprint"
            )
        }
    }

    // =========================================================================
    // 4. SANITIZED & ENCRYPTED PUBLISHING ENGINE (circles/{cid}/published/{ownerUid})
    // =========================================================================

    suspend fun publishProgressToCircle(
        circleId: String,
        ownerUid: String,
        sprint: PersonalSprint,
        habits: List<PersonalHabit>,
        daysByDate: Map<String, PersonalDay>
    ) {
        val cKey = vaultManager.getCircleKey(ownerUid, circleId)
        if (cKey == null) {
            Log.d(TAG, "publishProgressToCircle($circleId) deferred until circle encryption key arrives")
            return
        }
        val pubRef = db.collection("circles").document(circleId)
            .collection("published").document(ownerUid)

        val (publishedHabits, stats) = SprintStatsCalculator.calculateSanitizedForPublishing(
            sprint = sprint,
            habits = habits,
            daysByDate = daysByDate
        )
        val visibleHabitIds = publishedHabits.map { it.id }.toSet()

        val summaryModel = PublishedSummary(
            id = ownerUid,
            ownerUid = ownerUid,
            sprintId = sprint.id,
            sprintTitle = sprint.title.ifBlank { AppConfig.DEFAULT_SPRINT_TITLE }.take(80),
            startDate = sprint.startDate,
            endDate = sprint.endDate,
            habits = publishedHabits,
            overallRatePercent = stats.overallRatePercent,
            weekAveragePercent = stats.weekAveragePercent,
            totalDone = stats.totalDone,
            totalPossible = stats.totalPossible,
            activeHabitsCount = stats.activeHabitsCount,
            currentStreak = stats.currentStreak,
            todayPercent = stats.todayPercent,
            todayDate = SprintDateUtils.todayIso()
        )
        val summaryEnc = EncryptedPayloadCodec.encryptPublishedSummary(circleId, cKey, summaryModel)

        val summaryPayload = mapOf(
            "ownerUid" to ownerUid,
            "sprintId" to sprint.id,
            "sprintTitle" to "•",
            "startDate" to "1970-01-01",
            "endDate" to "1970-01-01",
            "habits" to emptyList<Map<String, Any>>(),
            "overallRatePercent" to 0,
            "weekAveragePercent" to 0,
            "totalDone" to 0,
            "totalPossible" to 0,
            "activeHabitsCount" to 0,
            "currentStreak" to 0,
            "todayPercent" to 0,
            "todayDate" to "1970-01-01",
            "enc" to summaryEnc,
            "updatedAt" to FieldValue.serverTimestamp()
        )

        val batch = db.batch()
        batch.set(pubRef, summaryPayload)

        val sprintDates = SprintDateUtils.datesInRange(sprint.startDate, sprint.endDate).toSet()
        daysByDate.forEach { (date, day) ->
            if (date !in sprintDates) return@forEach
            val sanitizedDoneIds = day.doneHabitIds.filter { it in visibleHabitIds }.distinct()
            val dayModel = PublishedDay(
                id = date,
                ownerUid = ownerUid,
                date = date,
                doneHabitIds = sanitizedDoneIds
            )
            val dayEnc = EncryptedPayloadCodec.encryptPublishedDay(circleId, cKey, dayModel)
            val dayRef = pubRef.collection("days").document(date)
            batch.set(
                dayRef,
                mapOf(
                    "ownerUid" to ownerUid,
                    "date" to date,
                    "doneHabitIds" to emptyList<String>(),
                    "enc" to dayEnc,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        }

        try {
            batch.commit().await()
        } catch (e: Exception) {
            Log.w(TAG, "publishProgressToCircle($circleId) skipped/failed: ${e.message}")
        }
    }

    suspend fun publishReflectionsToCircle(
        circleId: String,
        ownerUid: String,
        sprint: PersonalSprint,
        daysByDate: Map<String, PersonalDay>
    ) {
        val cKey = vaultManager.getCircleKey(ownerUid, circleId) ?: return
        val pubRef = db.collection("circles").document(circleId)
            .collection("published").document(ownerUid)
        val sprintDates = SprintDateUtils.datesInRange(sprint.startDate, sprint.endDate).toSet()

        val batch = db.batch()
        var hasWrites = false
        daysByDate.forEach { (date, day) ->
            if (date !in sprintDates) return@forEach
            val hasAnyReflection = day.freshness != null ||
                day.dayRating != null ||
                day.win.isNotBlank() ||
                day.moodTag.isNotBlank() ||
                day.focusMinutes != null ||
                day.sleepHours != null ||
                day.blocker.isNotBlank() ||
                day.tomorrowFocus.isNotBlank()
            if (!hasAnyReflection) return@forEach
            val refDoc = pubRef.collection("reflections").document(date)
            val refModel = PublishedReflection(
                id = date,
                ownerUid = ownerUid,
                date = date,
                freshness = day.freshness?.coerceIn(1, 10),
                dayRating = day.dayRating?.coerceIn(1, 10),
                win = day.win.take(300),
                moodTag = day.moodTag.take(40),
                focusMinutes = day.focusMinutes?.coerceIn(0, 720),
                sleepHours = day.sleepHours?.coerceIn(0.0, 24.0),
                blocker = day.blocker.take(200),
                tomorrowFocus = day.tomorrowFocus.take(200)
            )
            val enc = EncryptedPayloadCodec.encryptPublishedReflection(circleId, cKey, refModel)
            val payload = mapOf<String, Any>(
                "ownerUid" to ownerUid,
                "date" to date,
                "win" to "",
                "enc" to enc,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            batch.set(refDoc, payload)
            hasWrites = true
        }
        if (hasWrites) {
            runCatching { batch.commit().await() }
                .onFailure { Log.w(TAG, "publishReflectionsToCircle($circleId) failed: ${it.message}") }
        }
    }

    suspend fun deletePublishedProgressFromCircle(circleId: String, ownerUid: String) {
        val pubRef = db.collection("circles").document(circleId)
            .collection("published").document(ownerUid)
        runCatching {
            val dayDocs = pubRef.collection("days").get().await().documents
            if (dayDocs.isNotEmpty()) {
                val batch = db.batch()
                dayDocs.forEach { batch.delete(it.reference) }
                batch.commit().await()
            }
        }
        runCatching { pubRef.delete().await() }
    }

    suspend fun deletePublishedReflectionsFromCircle(circleId: String, ownerUid: String) {
        val pubRef = db.collection("circles").document(circleId)
            .collection("published").document(ownerUid)
        runCatching {
            val refDocs = pubRef.collection("reflections").get().await().documents
            if (refDocs.isNotEmpty()) {
                val batch = db.batch()
                refDocs.forEach { batch.delete(it.reference) }
                batch.commit().await()
            }
        }
    }

    suspend fun deleteAllPublishedFromCircle(circleId: String, ownerUid: String) {
        deletePublishedReflectionsFromCircle(circleId, ownerUid)
        deletePublishedProgressFromCircle(circleId, ownerUid)
    }

    // =========================================================================
    // 5. MUTUAL PEER READ STREAMS (Only subscribed when mutual check passes)
    // =========================================================================

    fun observePeerPublishedSummary(circleId: String, peerUid: String): Flow<PublishedSummary?> = callbackFlow {
        val reg = db.collection("circles").document(circleId)
            .collection("published").document(peerUid)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    if (error.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                        close(error)
                    } else {
                        trySend(null)
                    }
                    return@addSnapshotListener
                }
                val uid = auth.currentUser?.uid.orEmpty()
                val cKey = if (uid.isNotBlank()) vaultManager.getCircleKey(uid, circleId) else null
                val summary = snap?.toObject(
                    PublishedSummary::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )?.let { EncryptedPayloadCodec.decryptPublishedSummary(circleId, cKey, it) }
                trySend(summary)
            }
        awaitClose { reg.remove() }
    }.retryOnTransientPermissionDenied("observePeerPublishedSummary($circleId:$peerUid)", null)

    fun observePeerPublishedDays(circleId: String, peerUid: String): Flow<Map<String, PublishedDay>> = callbackFlow {
        val reg = db.collection("circles").document(circleId)
            .collection("published").document(peerUid)
            .collection("days")
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    if (error.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                        close(error)
                    } else {
                        trySend(emptyMap())
                    }
                    return@addSnapshotListener
                }
                val uid = auth.currentUser?.uid.orEmpty()
                val cKey = if (uid.isNotBlank()) vaultManager.getCircleKey(uid, circleId) else null
                val map = snap?.documents?.mapNotNull {
                    it.toObject(PublishedDay::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }?.map { EncryptedPayloadCodec.decryptPublishedDay(circleId, cKey, it) }
                    ?.associateBy { it.date.ifBlank { it.id } }
                    .orEmpty()
                trySend(map)
            }
        awaitClose { reg.remove() }
    }.retryOnTransientPermissionDenied("observePeerPublishedDays($circleId:$peerUid)", emptyMap())

    fun observePeerPublishedReflections(circleId: String, peerUid: String): Flow<Map<String, PublishedReflection>> = callbackFlow {
        val reg = db.collection("circles").document(circleId)
            .collection("published").document(peerUid)
            .collection("reflections")
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    if (error.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                        close(error)
                    } else {
                        trySend(emptyMap())
                    }
                    return@addSnapshotListener
                }
                val uid = auth.currentUser?.uid.orEmpty()
                val cKey = if (uid.isNotBlank()) vaultManager.getCircleKey(uid, circleId) else null
                val map = snap?.documents?.mapNotNull {
                    it.toObject(PublishedReflection::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }?.map { EncryptedPayloadCodec.decryptPublishedReflection(circleId, cKey, it) }
                    ?.associateBy { it.date.ifBlank { it.id } }
                    .orEmpty()
                trySend(map)
            }
        awaitClose { reg.remove() }
    }.retryOnTransientPermissionDenied("observePeerPublishedReflections($circleId:$peerUid)", emptyMap())

    // =========================================================================
    // 6. FULL ACCOUNT & DATA DELETION (handles owned circles transfer-or-delete)
    // =========================================================================

    suspend fun deleteAccountAndData(
        uid: String,
        circles: List<Circle>,
        ownedCircleTransfers: Map<String, String?>
    ) {
        val userDocRef = db.collection("users").document(uid)

        // 1. Clean up every circle membership & published data
        for (circle in circles) {
            if (circle.ownerUid == uid) {
                val transferTarget = ownedCircleTransfers[circle.id]
                if (!transferTarget.isNullOrBlank() && transferTarget in circle.memberUids && transferTarget != uid) {
                    deleteAllPublishedFromCircle(circle.id, uid)
                    transferOwnership(circle.id, uid, transferTarget)
                    leaveCircle(circle.id, uid)
                } else {
                    deleteCircleAsOwner(circle.id, uid)
                }
            } else {
                leaveCircle(circle.id, uid)
            }
        }

        // 2. Delete all private user sprints, habits, days, extended collections, vault backup, and profile
        val sprintsSnap = userDocRef.collection("sprints").get().await()
        for (sprintDoc in sprintsSnap.documents) {
            val habitsSnap = sprintDoc.reference.collection("habits").get().await()
            habitsSnap.documents.forEach { runCatching { it.reference.delete().await() } }
            val daysSnap = sprintDoc.reference.collection("days").get().await()
            daysSnap.documents.forEach { runCatching { it.reference.delete().await() } }
            runCatching { sprintDoc.reference.delete().await() }
        }
        listOf("todos", "scheduleEvents", "goals", "reviews", "screenTime", "vault").forEach { sub ->
            runCatching {
                userDocRef.collection(sub).get().await().documents.forEach { doc ->
                    runCatching { doc.reference.delete().await() }
                }
            }
        }
        runCatching { userDocRef.delete().await() }
        vaultManager.clearBlockStoreBackup(uid)
        vaultManager.wipeLocalKeysForDeletedAccount(uid)

        // 3. Delete Firebase Auth account
        try {
            auth.currentUser?.delete()?.await()
        } catch (e: Exception) {
            Log.w(TAG, "Auth account deletion requires recent login; data wiped, signing out.", e)
            auth.signOut()
            throw IllegalStateException("Your SprintCircle data was deleted. Please sign in again once if you also want to remove your Google auth token.")
        }
    }

    private suspend fun generateUniqueInviteCode(): String {
        repeat(8) {
            val candidate = buildString(AppConfig.INVITE_CODE_LENGTH) {
                repeat(AppConfig.INVITE_CODE_LENGTH) {
                    append(AppConfig.INVITE_CODE_ALPHABET[secureRandom.nextInt(AppConfig.INVITE_CODE_ALPHABET.length)])
                }
            }
            val exists = runCatching {
                db.collection("invites").document(candidate).get().await().exists()
            }.getOrDefault(false)
            if (!exists) return candidate
        }
        return buildString(AppConfig.INVITE_CODE_LENGTH) {
            repeat(AppConfig.INVITE_CODE_LENGTH) {
                append(AppConfig.INVITE_CODE_ALPHABET[secureRandom.nextInt(AppConfig.INVITE_CODE_ALPHABET.length)])
            }
        }
    }

    // =========================================================================
    // 7. SELF-HOSTED / GITHUB RELEASE IN-APP UPDATE CONFIG
    // =========================================================================

    suspend fun fetchAppUpdateConfig(): AppUpdateInfo? {
        if (auth.currentUser == null) return null
        val snap = db.collection("appConfig").document("androidUpdate").get().await()
        if (!snap.exists()) return null
        val data = snap.data ?: return null
        return AppUpdateInfo(
            id = snap.id,
            latestVersionCode = (data["latestVersionCode"] as? Number)?.toInt() ?: 0,
            latestVersionName = (data["latestVersionName"] as? String).orEmpty().trim(),
            apkUrl = (data["apkUrl"] as? String).orEmpty().trim(),
            releaseNotes = (data["releaseNotes"] as? String).orEmpty().trim(),
            forceUpdate = data["forceUpdate"] as? Boolean ?: false
        )
    }
}
