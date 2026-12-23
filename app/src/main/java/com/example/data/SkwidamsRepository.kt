package com.example.data

import android.content.Context
import com.example.R
import com.example.core.AppConfig
import com.example.core.OperationType
import com.example.core.QuotaConfig
import com.example.core.handleFirestoreError
import com.example.domain.AccessCode
import com.example.domain.ChatMessage
import com.example.domain.ConnectorState
import com.example.domain.Conversation
import com.example.domain.DailyUsage
import com.example.domain.DefaultModelsCatalog
import com.example.domain.EffortLevel
import com.example.domain.ModelConfig
import com.example.domain.SecurityTracker
import com.example.domain.UnlockedModel
import com.example.domain.UserProfile
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

sealed interface CodeRedeemResult {
    data class Success(val model: ModelConfig) : CodeRedeemResult
    data class Invalid(val messageFr: String) : CodeRedeemResult
    data class LockedOut(val remainingMinutes: Int) : CodeRedeemResult
}

/**
 * Dépôt Firestore unique. Utilise obligatoirement R.string.firestore_database_id.
 */
class SkwidamsRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val secureRandom = SecureRandom()

    private fun requireUserId(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("Utilisateur non connecté.")

    fun todayKey(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    // --- PROFIL ---

    suspend fun ensureUserProfile(user: FirebaseUser): Result<Unit> {
        val path = "users/${user.uid}"
        return try {
            val docRef = db.collection("users").document(user.uid)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val payload = mutableMapOf<String, Any>(
                    "userId" to user.uid,
                    "displayName" to (user.displayName?.take(60) ?: ""),
                    "email" to (user.email?.take(160) ?: ""),
                    "responseStyle" to "normal",
                    "defaultEffort" to "medium",
                    "defaultModelId" to "flash",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                user.photoUrl?.toString()?.take(500)?.let { payload["photoUrl"] = it }
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error ->
                    logStreamError(error, OperationType.GET, path, userId)
                    throw error
                }
        )
    }

    suspend fun updateUserSettings(
        userId: String,
        displayName: String,
        responseStyle: String,
        defaultEffort: String,
        defaultModelId: String
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            require(requireUserId() == userId)
            db.collection("users").document(userId).update(
                mapOf(
                    "displayName" to displayName.trim().take(60),
                    "responseStyle" to responseStyle,
                    "defaultEffort" to defaultEffort,
                    "defaultModelId" to defaultModelId,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- MODÈLES (CONFIG COLLECTION) ---

    fun observeModels(userId: String): Flow<List<ModelConfig>> = flow {
        val path = "models"
        emitAll(
            db.collection("models")
                .orderBy("order", Query.Direction.ASCENDING)
                .snapshots()
                .map { snapshot ->
                    val remote = snapshot.toObjects(
                        ModelConfig::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                    if (remote.isEmpty()) DefaultModelsCatalog.models else remote
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, userId)
                    emit(DefaultModelsCatalog.models)
                }
        )
    }

    suspend fun seedDefaultModelsIfAdmin(): Result<Unit> {
        if (!AppConfig.isVerifiedAdmin(auth.currentUser)) return Result.success(Unit)
        return try {
            val batch = db.batch()
            DefaultModelsCatalog.models.forEach { m ->
                val ref = db.collection("models").document(m.id)
                batch.set(
                    ref,
                    mapOf(
                        "name" to m.name,
                        "shortName" to m.shortName,
                        "version" to m.version,
                        "specialty" to m.specialty,
                        "description" to m.description,
                        "systemPrompt" to m.systemPrompt,
                        "free" to m.free,
                        "maxEffort" to m.maxEffort,
                        "order" to m.order,
                        "geminiModel" to m.geminiModel,
                        "fallbackModel" to m.fallbackModel,
                        "defaultWebSearch" to m.defaultWebSearch,
                        "codeTag" to m.codeTag,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "models")
            Result.failure(e)
        }
    }

    // --- CONVERSATIONS & MESSAGES ---

    fun observeConversations(userId: String): Flow<List<Conversation>> = flow {
        val path = "users/$userId/conversations"
        emitAll(
            db.collection("users").document(userId).collection("conversations")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Conversation::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    suspend fun createConversation(
        userId: String,
        title: String,
        modelId: String,
        effort: EffortLevel
    ): Result<String> {
        val path = "users/$userId/conversations"
        return try {
            require(requireUserId() == userId)
            val docRef = db.collection("users").document(userId).collection("conversations").document()
            docRef.set(
                mapOf(
                    "userId" to userId,
                    "title" to title.trim().take(120).ifBlank { "Nouvelle conversation" },
                    "modelId" to modelId,
                    "effort" to effort.id,
                    "lastMessagePreview" to "",
                    "messageCount" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun renameConversation(userId: String, convId: String, newTitle: String): Result<Unit> {
        val path = "users/$userId/conversations/$convId"
        return try {
            require(requireUserId() == userId)
            val clean = newTitle.trim().take(120)
            require(clean.isNotEmpty())
            db.collection("users").document(userId).collection("conversations").document(convId)
                .update(
                    mapOf(
                        "title" to clean,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteConversationCascade(userId: String, convId: String): Result<Unit> {
        val path = "users/$userId/conversations/$convId"
        return try {
            require(requireUserId() == userId)
            val convRef = db.collection("users").document(userId).collection("conversations").document(convId)
            val messagesSnap = convRef.collection("messages").get().await()
            val batch = db.batch()
            messagesSnap.documents.forEach { doc -> batch.delete(doc.reference) }
            batch.delete(convRef)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun observeMessages(userId: String, convId: String): Flow<List<ChatMessage>> = flow {
        val path = "users/$userId/conversations/$convId/messages"
        emitAll(
            db.collection("users").document(userId)
                .collection("conversations").document(convId)
                .collection("messages")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ChatMessage::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    suspend fun addMessage(
        userId: String,
        convId: String,
        role: String,
        text: String,
        modelId: String,
        effort: EffortLevel,
        webSearchUsed: Boolean = false,
        sources: List<String> = emptyList(),
        hasImage: Boolean = false,
        imagePrompt: String? = null
    ): Result<String> {
        val path = "users/$userId/conversations/$convId/messages"
        return try {
            require(requireUserId() == userId)
            val convRef = db.collection("users").document(userId).collection("conversations").document(convId)
            val msgRef = convRef.collection("messages").document()
            val safeText = text.take(32_000)
            val payload = mutableMapOf<String, Any>(
                "userId" to userId,
                "role" to role,
                "text" to safeText,
                "modelId" to modelId,
                "effort" to effort.id,
                "webSearchUsed" to webSearchUsed,
                "sources" to sources.take(12),
                "hasImage" to hasImage,
                "createdAt" to FieldValue.serverTimestamp()
            )
            if (!imagePrompt.isNullOrBlank()) {
                payload["imagePrompt"] = imagePrompt.take(1000)
            }
            val batch = db.batch()
            batch.set(msgRef, payload)
            batch.update(
                convRef,
                mapOf(
                    "modelId" to modelId,
                    "effort" to effort.id,
                    "lastMessagePreview" to safeText.replace("\n", " ").take(120),
                    "messageCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(msgRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- MODÈLES DÉBLOQUÉS & CODES D'ACCÈS ---

    fun observeUnlockedModels(userId: String): Flow<Set<String>> = flow {
        val path = "users/$userId/unlockedModels"
        emitAll(
            db.collection("users").document(userId).collection("unlockedModels")
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.map { it.id }.toSet()
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    suspend fun redeemAccessCode(userId: String, rawInput: String): CodeRedeemResult {
        val normalized = rawInput.trim().uppercase(Locale.US)
        val genericError = CodeRedeemResult.Invalid("Code invalide ou déjà utilisé.")
        val trackerRef = db.collection("users").document(userId).collection("security").document("codeAttempts")
        val nowMs = System.currentTimeMillis()

        // Vérification du blocage local/Firestore (5 échecs en 15 min)
        val tracker = try {
            val snap = trackerRef.get().await()
            if (snap.exists()) snap.toObject(SecurityTracker::class.java) else null
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }

        if (tracker != null && tracker.lockedUntilMs > nowMs) {
            val remainingMin = ((tracker.lockedUntilMs - nowMs) / 60_000L).toInt().coerceAtLeast(1)
            return CodeRedeemResult.LockedOut(remainingMin)
        }

        // Format invalide -> même message d'erreur générique + incrément d'échec
        if (!AppConfig.CODE_REGEX.matches(normalized)) {
            recordFailedCodeAttempt(userId, tracker, nowMs)
            return genericError
        }

        return try {
            val uid = requireUserId()
            require(uid == userId)
            val codeRef = db.collection("accessCodes").document(normalized)
            val codeSnap = codeRef.get().await()
            if (!codeSnap.exists()) {
                recordFailedCodeAttempt(userId, tracker, nowMs)
                return genericError
            }
            val alreadyUsed = codeSnap.getBoolean("used") ?: true
            val modelId = codeSnap.getString("modelId").orEmpty()
            val targetModel = DefaultModelsCatalog.models.firstOrNull { it.id == modelId && !it.free }
            if (alreadyUsed || targetModel == null) {
                recordFailedCodeAttempt(userId, tracker, nowMs)
                return genericError
            }

            // Opération ATOMIQUE : marque le code comme utilisé ET crée unlockedModels/{modelId}
            val unlockRef = db.collection("users").document(uid)
                .collection("unlockedModels").document(modelId)

            val batch = db.batch()
            val codeUpdate = mutableMapOf<String, Any>(
                "used" to true,
                "usedBy" to uid,
                "usedAt" to FieldValue.serverTimestamp()
            )
            auth.currentUser?.email?.take(160)?.let { codeUpdate["usedByEmail"] = it }
            batch.update(codeRef, codeUpdate)
            batch.set(
                unlockRef,
                mapOf(
                    "userId" to uid,
                    "modelId" to modelId,
                    "codeId" to normalized,
                    "unlockedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()

            // Réinitialise le compteur d'échecs en cas de succès
            runCatching {
                trackerRef.set(
                    mapOf(
                        "userId" to uid,
                        "failedAttempts" to 0L,
                        "windowStartMs" to nowMs,
                        "lockedUntilMs" to 0L,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            CodeRedeemResult.Success(targetModel)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Ne jamais journaliser le code saisi !
            handleFirestoreError(e, OperationType.WRITE, "accessCodes/[REDACTED]")
            recordFailedCodeAttempt(userId, tracker, nowMs)
            genericError
        }
    }

    private suspend fun recordFailedCodeAttempt(
        userId: String,
        previous: SecurityTracker?,
        nowMs: Long
    ) {
        try {
            val windowExpired = previous == null || (nowMs - previous.windowStartMs) > QuotaConfig.CODE_LOCKOUT_WINDOW_MS
            val windowStart = if (windowExpired) nowMs else previous.windowStartMs
            val attempts = if (windowExpired) 1L else (previous.failedAttempts + 1L)
            val lockedUntil = if (attempts >= QuotaConfig.MAX_FAILED_CODE_ATTEMPTS) {
                nowMs + QuotaConfig.CODE_LOCKOUT_WINDOW_MS
            } else 0L

            db.collection("users").document(userId).collection("security").document("codeAttempts")
                .set(
                    mapOf(
                        "userId" to userId,
                        "failedAttempts" to attempts,
                        "windowStartMs" to windowStart,
                        "lockedUntilMs" to lockedUntil,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
        } catch (_: Exception) {
        }
    }

    // --- ADMIN CODES ---

    fun observeAllAccessCodes(userId: String): Flow<List<AccessCode>> = flow {
        val path = "accessCodes"
        emitAll(
            db.collection("accessCodes")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        AccessCode::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    suspend fun generateAccessCodesBatch(modelId: String, quantity: Int): Result<List<String>> {
        val path = "accessCodes"
        return try {
            val user = auth.currentUser ?: throw IllegalStateException("Non connecté.")
            if (!AppConfig.isVerifiedAdmin(user)) {
                throw SecurityException("Réservé à l'administrateur.")
            }
            val model = DefaultModelsCatalog.models.firstOrNull { it.id == modelId && !it.free }
                ?: throw IllegalArgumentException("Modèle invalide.")
            val count = quantity.coerceIn(1, QuotaConfig.MAX_ADMIN_BATCH_SIZE)
            val generated = mutableListOf<String>()
            val batch = db.batch()
            repeat(count) {
                val randomPart = buildString(AppConfig.CODE_RANDOM_LENGTH) {
                    repeat(AppConfig.CODE_RANDOM_LENGTH) {
                        append(AppConfig.CODE_ALPHABET[secureRandom.nextInt(AppConfig.CODE_ALPHABET.length)])
                    }
                }
                val codeId = "SKWID-$randomPart-${model.codeTag}"
                generated.add(codeId)
                val ref = db.collection("accessCodes").document(codeId)
                batch.set(
                    ref,
                    mapOf(
                        "modelId" to model.id,
                        "modelTag" to model.codeTag,
                        "used" to false,
                        "createdBy" to user.uid,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(generated)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- QUOTAS QUOTIDIENS ---

    fun observeTodayUsage(userId: String): Flow<DailyUsage?> = flow {
        val dayKey = todayKey()
        val path = "users/$userId/usage/$dayKey"
        emitAll(
            db.collection("users").document(userId).collection("usage").document(dayKey)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(DailyUsage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error ->
                    logStreamError(error, OperationType.GET, path, userId)
                    throw error
                }
        )
    }

    suspend fun incrementMessageUsage(userId: String, modelId: String): Result<Unit> {
        val dayKey = todayKey()
        val path = "users/$userId/usage/$dayKey"
        return try {
            require(requireUserId() == userId)
            val docRef = db.collection("users").document(userId).collection("usage").document(dayKey)
            val snap = docRef.get().await()
            val fieldName = when (modelId) {
                "flash" -> "flashMessages"
                "muse" -> "museMessages"
                "code" -> "codeMessages"
                "scout" -> "scoutMessages"
                "abyss" -> "abyssMessages"
                else -> "flashMessages"
            }
            if (!snap.exists()) {
                val payload = mutableMapOf<String, Any>(
                    "userId" to userId,
                    "dayKey" to dayKey,
                    "totalMessages" to 1L,
                    "flashMessages" to 0L,
                    "museMessages" to 0L,
                    "codeMessages" to 0L,
                    "scoutMessages" to 0L,
                    "abyssMessages" to 0L,
                    "imagesGenerated" to 0L,
                    "lastMessageAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                payload[fieldName] = 1L
                docRef.set(payload).await()
            } else {
                docRef.update(
                    mapOf(
                        "totalMessages" to FieldValue.increment(1L),
                        fieldName to FieldValue.increment(1L),
                        "lastMessageAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun incrementImageUsage(userId: String): Result<Unit> {
        val dayKey = todayKey()
        val path = "users/$userId/usage/$dayKey"
        return try {
            require(requireUserId() == userId)
            val docRef = db.collection("users").document(userId).collection("usage").document(dayKey)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                docRef.set(
                    mapOf(
                        "userId" to userId,
                        "dayKey" to dayKey,
                        "totalMessages" to 0L,
                        "flashMessages" to 0L,
                        "museMessages" to 0L,
                        "codeMessages" to 0L,
                        "scoutMessages" to 0L,
                        "abyssMessages" to 0L,
                        "imagesGenerated" to 1L,
                        "lastMessageAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.update(
                    mapOf(
                        "imagesGenerated" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- CONNECTEURS ---

    fun observeConnectors(userId: String): Flow<Map<String, Boolean>> = flow {
        val path = "users/$userId/connectors"
        emitAll(
            db.collection("users").document(userId).collection("connectors")
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.associate { it.id to (it.getBoolean("enabled") ?: false) }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    suspend fun setConnectorEnabled(userId: String, connectorId: String, enabled: Boolean): Result<Unit> {
        val path = "users/$userId/connectors/$connectorId"
        return try {
            require(requireUserId() == userId)
            require(connectorId in listOf("gmail", "calendar", "drive"))
            val ref = db.collection("users").document(userId).collection("connectors").document(connectorId)
            ref.set(
                mapOf(
                    "userId" to userId,
                    "connectorId" to connectorId,
                    "enabled" to enabled,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    private fun logStreamError(error: Throwable, op: OperationType, path: String, expectedUid: String) {
        val fsError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (fsError == null && error is CancellationException) return
        val toLog = fsError ?: (error as? Exception)
        if (toLog != null && auth.currentUser?.uid == expectedUid) {
            handleFirestoreError(toLog, op, path)
        }
    }
}
