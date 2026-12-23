package com.example.core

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

    val currentUser = try {
        FirebaseAuth.getInstance().currentUser
    } catch (_: Exception) {
        null
    }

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
        put("error", rootError.message ?: rootError.javaClass.simpleName)
        put("operationType", operationType.value)
        put("path", path)
        put("authInfo", authInfoJson)
    }

    val jsonString = errorInfoJson.toString()
    Log.e("FirestoreError", "Firestore Error: $jsonString")
    return jsonString
}

fun userFriendlyFirestoreError(exception: Throwable): String {
    val causes = generateSequence(exception) { it.cause }
    val fsError = causes.firstOrNull { it is FirebaseFirestoreException } as? FirebaseFirestoreException
    return when (fsError?.code) {
        FirebaseFirestoreException.Code.PERMISSION_DENIED ->
            "Accès refusé. Vérifiez que vous êtes bien connecté."
        FirebaseFirestoreException.Code.UNAVAILABLE ->
            "Service temporairement indisponible. Vérifiez votre connexion."
        FirebaseFirestoreException.Code.RESOURCE_EXHAUSTED ->
            "Quota quotidien atteint. Réessayez demain."
        FirebaseFirestoreException.Code.NOT_FOUND ->
            "Élément introuvable."
        FirebaseFirestoreException.Code.DEADLINE_EXCEEDED ->
            "Délai dépassé. Veuillez réessayer."
        else -> "Une erreur réseau s'est produite. Veuillez réessayer."
    }
}
