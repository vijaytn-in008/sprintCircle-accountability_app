package com.example.firebase

import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import org.json.JSONArray
import org.json.JSONObject

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write"),
}

fun handleFirestoreError(
    exception: Throwable,
    operationType: OperationType,
    path: String?
): String {
    val causes = generateSequence(exception) { it.cause }
    val rootError = causes.firstOrNull { it is FirebaseFirestoreException }
        ?: causes.firstOrNull { it !is CancellationException }
        ?: exception

    val auth = FirebaseAuth.getInstance()
    val currentUser = auth.currentUser

    val providerInfoList = currentUser?.providerData?.map { provider ->
        JSONObject().apply {
            put("providerId", provider.providerId)
            put("email", provider.email)
        }
    } ?: emptyList()

    val authInfoJson = JSONObject().apply {
        put("userId", currentUser?.uid)
        put("email", currentUser?.email)
        put("emailVerified", currentUser?.isEmailVerified)
        put("tenantId", currentUser?.tenantId)
        put("providerInfo", JSONArray(providerInfoList))
    }

    val errorInfoJson = JSONObject().apply {
        put("error", rootError.message ?: rootError.toString())
        put("operationType", operationType.value)
        put("path", path)
        put("authInfo", authInfoJson)
    }

    val jsonString = errorInfoJson.toString()
    Log.e("FirestoreError", "Firestore Error: $jsonString")
    return jsonString
}

fun friendlyFirestoreMessage(exception: Throwable, fallback: String): String {
    val root = generateSequence(exception) { it.cause }
        .filterIsInstance<FirebaseFirestoreException>()
        .firstOrNull()
    return when (root?.code) {
        FirebaseFirestoreException.Code.UNAVAILABLE ->
            "You're offline right now. Changes are saved locally and will sync when you're back online."
        FirebaseFirestoreException.Code.PERMISSION_DENIED ->
            "You don't have permission for this action."
        FirebaseFirestoreException.Code.NOT_FOUND ->
            "That item no longer exists."
        FirebaseFirestoreException.Code.RESOURCE_EXHAUSTED ->
            "Daily free-tier limit reached. Please try again tomorrow."
        else -> root?.localizedMessage ?: exception.localizedMessage ?: fallback
    }
}

object FirestoreErrorHandler {
    fun handleFirestoreError(
        exception: Throwable,
        operationType: OperationType,
        path: String?
    ): Nothing {
        com.example.firebase.handleFirestoreError(exception, operationType, path)
        throw exception
    }

    fun friendlyMessage(exception: Throwable, fallback: String = "Something went wrong. Please try again."): String =
        friendlyFirestoreMessage(exception, fallback)
}

