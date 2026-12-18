package com.example.security

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.util.Log
import java.security.KeyFactory
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.MessageDigest
import java.security.PrivateKey
import java.security.PublicKey
import java.security.SecureRandom
import java.security.spec.ECGenParameterSpec
import java.security.spec.PKCS8EncodedKeySpec
import java.security.spec.X509EncodedKeySpec
import javax.crypto.Cipher
import javax.crypto.KeyAgreement
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

private const val TAG = "ZeroKnowledgeCrypto"

/**
 * Pure client-side zero-knowledge cryptography primitives:
 * - AES-256-GCM authenticated encryption ("e2ee:v1:<iv_b64>:<ct_b64>")
 * - ECDH (secp256r1 / P-256) key exchange for circle group-key envelopes
 * - PBKDF2-HMAC-SHA256 (150,000 iterations) for optional user recovery backup
 * - AndroidKeyStore wrapping for protecting local vault keys at rest on device
 */
object ZeroKnowledgeCrypto {

    const val ENVELOPE_PREFIX = "e2ee:v1:"
    const val PBKDF2_ITERATIONS = 150_000
    const val PBKDF2_ALGORITHM = "PBKDF2_HMAC_SHA256"

    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val KEYSTORE_ALIAS = "sprintcircle_keystore_wrapper_v1"
    private const val AES_GCM_TRANSFORMATION = "AES/GCM/NoPadding"
    private const val GCM_TAG_BITS = 128
    private const val GCM_IV_BYTES = 12
    private const val AES_KEY_BYTES = 32

    private val secureRandom = SecureRandom()

    fun isEncryptedPayload(value: String?): Boolean =
        !value.isNullOrBlank() && value.startsWith(ENVELOPE_PREFIX)

    fun generateAesKey(): ByteArray = ByteArray(AES_KEY_BYTES).also { secureRandom.nextBytes(it) }

    fun generateSalt(): ByteArray = ByteArray(16).also { secureRandom.nextBytes(it) }

    fun toBase64(bytes: ByteArray): String = Base64.encodeToString(bytes, Base64.NO_WRAP)

    fun fromBase64(encoded: String): ByteArray = Base64.decode(encoded, Base64.NO_WRAP)

    fun encryptAesGcm(key: ByteArray, plaintext: String, aad: String = ""): String {
        val iv = ByteArray(GCM_IV_BYTES).also { secureRandom.nextBytes(it) }
        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(GCM_TAG_BITS, iv))
        if (aad.isNotEmpty()) {
            cipher.updateAAD(aad.toByteArray(Charsets.UTF_8))
        }
        val ciphertext = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
        return "$ENVELOPE_PREFIX${toBase64(iv)}:${toBase64(ciphertext)}"
    }

    fun decryptAesGcm(key: ByteArray, encoded: String, aad: String = ""): String {
        require(encoded.startsWith(ENVELOPE_PREFIX)) { "Unsupported ciphertext format." }
        val body = encoded.removePrefix(ENVELOPE_PREFIX)
        val parts = body.split(":")
        require(parts.size == 2) { "Malformed ciphertext payload." }
        val iv = fromBase64(parts[0])
        val ciphertext = fromBase64(parts[1])
        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(GCM_TAG_BITS, iv))
        if (aad.isNotEmpty()) {
            cipher.updateAAD(aad.toByteArray(Charsets.UTF_8))
        }
        val plaintextBytes = cipher.doFinal(ciphertext)
        return String(plaintextBytes, Charsets.UTF_8)
    }

    // -------------------------------------------------------------------------
    // ECDH (secp256r1 / P-256) Key Exchange for Circle Keys
    // -------------------------------------------------------------------------

    fun generateEcKeyPair(): KeyPair {
        val kpg = KeyPairGenerator.getInstance("EC")
        kpg.initialize(ECGenParameterSpec("secp256r1"), secureRandom)
        return kpg.generateKeyPair()
    }

    fun encodePublicKey(publicKey: PublicKey): String = toBase64(publicKey.encoded)

    fun encodePrivateKey(privateKey: PrivateKey): String = toBase64(privateKey.encoded)

    fun decodePublicKey(encodedB64: String): PublicKey {
        val spec = X509EncodedKeySpec(fromBase64(encodedB64))
        return KeyFactory.getInstance("EC").generatePublic(spec)
    }

    fun decodePrivateKey(encodedB64: String): PrivateKey {
        val spec = PKCS8EncodedKeySpec(fromBase64(encodedB64))
        return KeyFactory.getInstance("EC").generatePrivate(spec)
    }

    /**
     * Derives a 256-bit wrapping key from ECDH shared secret + domain separation context.
     */
    fun deriveCircleWrappingKey(
        myPrivateKey: PrivateKey,
        peerPublicKey: PublicKey,
        circleId: String
    ): ByteArray {
        val agreement = KeyAgreement.getInstance("ECDH")
        agreement.init(myPrivateKey)
        agreement.doPhase(peerPublicKey, true)
        val sharedSecret = agreement.generateSecret()
        return MessageDigest.getInstance("SHA-256").apply {
            update(sharedSecret)
            update(":sprintcircle:ecdh:v1:".toByteArray(Charsets.UTF_8))
            update(circleId.toByteArray(Charsets.UTF_8))
        }.digest()
    }

    // -------------------------------------------------------------------------
    // PBKDF2-HMAC-SHA256 for Passphrase-Protected Cloud Vault Backups
    // -------------------------------------------------------------------------

    fun derivePassphraseKey(
        passphrase: String,
        salt: ByteArray,
        iterations: Int = PBKDF2_ITERATIONS
    ): ByteArray {
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val spec = PBEKeySpec(passphrase.toCharArray(), salt, iterations, 256)
        return factory.generateSecret(spec).encoded
    }

    // -------------------------------------------------------------------------
    // AndroidKeyStore Local Key Wrapping (Device At-Rest Protection)
    // -------------------------------------------------------------------------

    private fun getOrCreateKeystoreSecret(): SecretKey? {
        return try {
            val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            val existing = ks.getKey(KEYSTORE_ALIAS, null) as? SecretKey
            if (existing != null) return existing

            val kg = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
            val spec = KeyGenParameterSpec.Builder(
                KEYSTORE_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .setRandomizedEncryptionRequired(true)
                .build()
            kg.init(spec)
            kg.generateKey()
        } catch (e: Exception) {
            Log.w(TAG, "AndroidKeyStore unavailable, falling back to raw local pref wrapping: ${e.message}")
            null
        }
    }

    fun wrapWithDeviceKeystore(rawBytes: ByteArray): String {
        val ksKey = getOrCreateKeystoreSecret()
        if (ksKey != null) {
            try {
                val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
                cipher.init(Cipher.ENCRYPT_MODE, ksKey)
                val iv = cipher.iv
                val ct = cipher.doFinal(rawBytes)
                return "ks:v1:${toBase64(iv)}:${toBase64(ct)}"
            } catch (e: Exception) {
                Log.w(TAG, "Keystore wrap failed, storing raw fallback: ${e.message}")
            }
        }
        return "raw:v1:${toBase64(rawBytes)}"
    }

    fun unwrapWithDeviceKeystore(encoded: String): ByteArray? {
        return try {
            when {
                encoded.startsWith("ks:v1:") -> {
                    val parts = encoded.removePrefix("ks:v1:").split(":")
                    if (parts.size != 2) return null
                    val ksKey = getOrCreateKeystoreSecret() ?: return null
                    val iv = fromBase64(parts[0])
                    val ct = fromBase64(parts[1])
                    val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
                    cipher.init(Cipher.DECRYPT_MODE, ksKey, GCMParameterSpec(GCM_TAG_BITS, iv))
                    cipher.doFinal(ct)
                }
                encoded.startsWith("raw:v1:") -> fromBase64(encoded.removePrefix("raw:v1:"))
                else -> null
            }
        } catch (e: Exception) {
            Log.w(TAG, "Keystore unwrap failed: ${e.message}")
            null
        }
    }
}
