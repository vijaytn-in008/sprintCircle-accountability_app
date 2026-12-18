package com.example.security

import android.content.Context
import android.util.Log
import androidx.credentials.CreatePasswordRequest
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import androidx.credentials.GetPasswordOption
import androidx.credentials.PasswordCredential
import androidx.credentials.exceptions.CreateCredentialCancellationException
import androidx.credentials.exceptions.CreateCredentialException
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.example.ui.auth.findActivity
import com.google.android.gms.auth.blockstore.Blockstore
import com.google.android.gms.auth.blockstore.DeleteBytesRequest
import com.google.android.gms.auth.blockstore.RetrieveBytesRequest
import com.google.android.gms.auth.blockstore.StoreBytesData
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await

private const val TAG = "GoogleVaultBackup"

/**
 * WhatsApp/Google-style encrypted key backup & restore for SprintCircle's zero-knowledge vault:
 *
 * 1. **Android Block Store (`play-services-auth-blockstore`)**:
 *    Automatically stores the user's encrypted-at-rest `SCKEY1:...` bundle locally and
 *    backs it up end-to-end encrypted to Google Cloud when device lock-screen E2EE is available.
 *    Handles silent reinstalls and Android device-to-device transfers with zero user friction.
 *
 * 2. **Google Password Manager (`CredentialManager` Password Credential)**:
 *    Saves and restores the `SCKEY1:...` key into the user's Google Account Password Manager so
 *    cross-device / sideloaded installs work with a single tap—even on sideloaded APKs without
 *    Google Cloud OAuth verification.
 */
object GoogleVaultBackupHelper {

    private fun blockStoreKeyFor(uid: String): String = "sprintcircle_vault_$uid"

    suspend fun saveToBlockStore(
        context: Context,
        uid: String,
        recoveryPayload: String
    ): Boolean {
        val bytes = recoveryPayload.toByteArray(Charsets.UTF_8)
        // Block Store max payload size per key is 4096 bytes
        if (bytes.size > 4096) return false

        return try {
            val client = Blockstore.getClient(context.applicationContext)
            val e2eeAvailable = runCatching { client.isEndToEndEncryptionAvailable.await() }
                .getOrDefault(false)
            val storeRequest = StoreBytesData.Builder()
                .setKey(blockStoreKeyFor(uid))
                .setBytes(bytes)
                .setShouldBackupToCloud(e2eeAvailable)
                .build()
            client.storeBytes(storeRequest).await()
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.d(TAG, "Block Store save unavailable: ${e.javaClass.simpleName}: ${e.message}")
            false
        }
    }

    suspend fun restoreFromBlockStore(
        context: Context,
        uid: String
    ): String? {
        return try {
            val client = Blockstore.getClient(context.applicationContext)
            val key = blockStoreKeyFor(uid)
            val request = RetrieveBytesRequest.Builder()
                .setKeys(listOf(key))
                .build()
            val response = client.retrieveBytes(request).await()
            val data = response.blockstoreDataMap[key]?.bytes ?: return null
            val decoded = String(data, Charsets.UTF_8).trim()
            decoded.takeIf { it.startsWith("SCKEY1:") }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.d(TAG, "Block Store restore unavailable: ${e.javaClass.simpleName}: ${e.message}")
            null
        }
    }

    suspend fun clearFromBlockStore(
        context: Context,
        uid: String
    ) {
        try {
            val client = Blockstore.getClient(context.applicationContext)
            val deleteRequest = DeleteBytesRequest.Builder()
                .setKeys(listOf(blockStoreKeyFor(uid)))
                .build()
            client.deleteBytes(deleteRequest).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.d(TAG, "Block Store delete skipped: ${e.message}")
        }
    }

    /**
     * Prompts Google Password Manager via Jetpack CredentialManager to save the user's
     * `SCKEY1:...` vault key synced to their Google Account.
     */
    suspend fun saveToGooglePasswordManager(
        context: Context,
        accountLabel: String,
        recoveryKey: String
    ): Result<Unit> {
        val activity = context.findActivity()
            ?: return Result.failure(IllegalStateException("Open SprintCircle to save your key to Google."))
        val safeId = accountLabel.trim().ifBlank { "SprintCircle Backup" }.take(80)
        return try {
            val cm = CredentialManager.create(activity)
            val req = CreatePasswordRequest(id = safeId, password = recoveryKey)
            cm.createCredential(activity, req)
            Result.success(Unit)
        } catch (e: CreateCredentialCancellationException) {
            Result.failure(IllegalStateException("Google backup save was cancelled."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: CreateCredentialException) {
            Log.w(TAG, "CreatePasswordRequest failed: ${e.type} / ${e.errorMessage}", e)
            Result.failure(
                IllegalStateException(
                    "Couldn't save to Google Password Manager. Make sure Google Password Manager is enabled in device settings, or set a 6-digit Backup PIN instead."
                )
            )
        } catch (e: Exception) {
            Log.e(TAG, "Unexpected error saving key to Google Password Manager", e)
            Result.failure(IllegalStateException(e.localizedMessage ?: "Couldn't save backup to Google."))
        }
    }

    /**
     * Prompts Google Password Manager via Jetpack CredentialManager to pick and return a saved
     * `SCKEY1:...` vault key.
     */
    suspend fun restoreFromGooglePasswordManager(
        context: Context
    ): Result<String> {
        val activity = context.findActivity()
            ?: return Result.failure(IllegalStateException("Reopen the app to restore from Google."))
        return try {
            val cm = CredentialManager.create(activity)
            val req = GetCredentialRequest.Builder()
                .addCredentialOption(GetPasswordOption())
                .build()
            val response = cm.getCredential(activity, req)
            val cred = response.credential
            if (cred is PasswordCredential && cred.password.trim().startsWith("SCKEY1:")) {
                Result.success(cred.password.trim())
            } else {
                Result.failure(IllegalStateException("That saved entry isn't a SprintCircle encryption key."))
            }
        } catch (e: GetCredentialCancellationException) {
            Result.failure(IllegalStateException("Google restore was cancelled."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: NoCredentialException) {
            Result.failure(
                IllegalStateException(
                    "No SprintCircle backup key was found in Google Password Manager for this device."
                )
            )
        } catch (e: GetCredentialException) {
            Log.w(TAG, "GetPasswordOption failed: ${e.type} / ${e.errorMessage}", e)
            Result.failure(
                IllegalStateException(
                    e.localizedMessage ?: "Couldn't read backup key from Google Password Manager."
                )
            )
        } catch (e: Exception) {
            Log.e(TAG, "Unexpected error restoring key from Google Password Manager", e)
            Result.failure(IllegalStateException(e.localizedMessage ?: "Couldn't restore backup from Google."))
        }
    }
}
