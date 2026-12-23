package com.example.firebase

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import org.json.JSONObject

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write")
}

private const val TAG = "FirestoreError"

/**
 * Logs structured JSON context for Firestore failures and returns the original exception
 * wrapped with a user-friendly Thai message when helpful.
 */
fun handleFirestoreError(
    error: Exception,
    operationType: OperationType,
    path: String?
): Exception {
    val user = runCatching { Firebase.auth.currentUser }.getOrNull()
    val payload = JSONObject().apply {
        put("error", error.message ?: error.javaClass.simpleName)
        put("operationType", operationType.value)
        put("path", path ?: JSONObject.NULL)
        put(
            "authInfo",
            JSONObject().apply {
                put("userId", user?.uid ?: JSONObject.NULL)
                put("email", user?.email ?: JSONObject.NULL)
                put("isAuthenticated", user != null)
            }
        )
    }
    Log.e(TAG, payload.toString())
    return error
}
