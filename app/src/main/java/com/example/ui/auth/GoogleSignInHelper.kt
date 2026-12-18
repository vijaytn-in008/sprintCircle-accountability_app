package com.example.ui.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.example.data.network.ConnectivityObserver
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

private const val TAG = "Auth"

internal tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/**
 * Silent auto-sign-in attempt on cold start when Firebase Auth has no persisted session yet.
 * Uses GetGoogleIdOption in its own single-option GetCredentialRequest (API 36 compliant).
 */
fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onComplete: () -> Unit
) {
    if (Firebase.auth.currentUser != null) {
        onComplete()
        return
    }
    val activity = context.findActivity() ?: run {
        onComplete()
        return
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onComplete()
        return
    }

    val googleIdOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(true)
        .build()

    val request = GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()

    scope.launch {
        try {
            val result = credentialManager.getCredential(activity, request)
            val cred = result.credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val idToken = GoogleIdTokenCredential.createFrom(cred.data).idToken
                Firebase.auth.signInWithCredential(
                    GoogleAuthProvider.getCredential(idToken, null)
                ).await()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.d(TAG, "Silent auto sign-in unavailable: ${e.javaClass.simpleName}")
        } finally {
            onComplete()
        }
    }
}

/**
 * Interactive Google Sign-In flow using GetSignInWithGoogleOption exclusively (one option per request).
 * Handles cancellation, offline state, and token/auth errors with actionable user-facing messages.
 */
fun launchGoogleSignIn(
    context: Context,
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onSuccess: () -> Unit,
    onCancelled: (String) -> Unit,
    onError: (String) -> Unit
) {
    val activity = context.findActivity() ?: run {
        onError("Unable to open Google Sign-In right now. Please reopen the app and try again.")
        return
    }

    if (!ConnectivityObserver(context).isCurrentlyOnline()) {
        onError("You appear to be offline. Connect to the internet and tap Retry to sign in.")
        return
    }

    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onError("Google Sign-In is missing its web client configuration. Please rebuild the app.")
        return
    }

    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(signInOption)
        .build()

    scope.launch {
        try {
            val result = credentialManager.getCredential(activity, request)
            val cred = result.credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val googleCred = GoogleIdTokenCredential.createFrom(cred.data)
                val firebaseCred = GoogleAuthProvider.getCredential(googleCred.idToken, null)
                Firebase.auth.signInWithCredential(firebaseCred).await()
                onSuccess()
            } else {
                onError("We received an unexpected sign-in token. Please tap Retry.")
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w(TAG, "Google Sign-In flow cancelled or dismissed: ${e.message}", e)
            onCancelled("Sign-in was cancelled. Tap Retry when you're ready to pick your Google account.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: NoCredentialException) {
            Log.w(TAG, "No Google credential available: ${e.message}", e)
            onError("No Google account was found on this device. Add a Google account in Android Settings and tap Retry.")
        } catch (e: FirebaseNetworkException) {
            Log.e(TAG, "Network error during Firebase sign-in", e)
            onError("Couldn't reach Google Sign-In. Check your internet connection and tap Retry.")
        } catch (e: FirebaseAuthException) {
            Log.e(TAG, "Firebase auth token error: ${e.errorCode}", e)
            onError("Google sign-in token couldn't be verified (${e.errorCode}). Please tap Retry.")
        } catch (e: GetCredentialException) {
            Log.e(TAG, "Credential Manager error", e)
            val msg = if (!ConnectivityObserver(context).isCurrentlyOnline()) {
                "You're offline. Connect to the internet and tap Retry."
            } else {
                e.localizedMessage ?: "Google Sign-In failed. Please tap Retry."
            }
            onError(msg)
        } catch (e: Exception) {
            Log.e(TAG, "Unexpected Google Sign-In failure", e)
            onError(e.localizedMessage ?: "Something went wrong signing in. Please tap Retry.")
        }
    }
}

/**
 * Safely clears Credential Manager state and signs out of Firebase Auth inside NonCancellable
 * so UI unmount never interrupts teardown.
 */
fun signOutSafely(
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onComplete: () -> Unit = {}
) {
    scope.launch {
        withContext(NonCancellable) {
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w(TAG, "Could not clear credential state: ${e.message}")
            } finally {
                Firebase.auth.signOut()
                onComplete()
            }
        }
    }
}
