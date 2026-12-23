package com.example.domain

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class EffortLevel(
    val id: String,
    val labelFr: String,
    val shortFr: String,
    val rank: Int,
    val promptInstruction: String
) {
    LOW(
        id = "low",
        labelFr = "Faible",
        shortFr = "Faible",
        rank = 1,
        promptInstruction = "Effort FAIBLE : réponds de façon directe, rapide et concise, sans détour inutile."
    ),
    MEDIUM(
        id = "medium",
        labelFr = "Moyen",
        shortFr = "Moyen",
        rank = 2,
        promptInstruction = "Effort MOYEN : équilibre clarté, précision et concision."
    ),
    HIGH(
        id = "high",
        labelFr = "Élevé",
        shortFr = "Élevé",
        rank = 3,
        promptInstruction = "Effort ÉLEVÉ : structure ta réflexion, vérifie les points sensibles et donne une réponse solide."
    ),
    MAX(
        id = "max",
        labelFr = "Max",
        shortFr = "Max",
        rank = 4,
        promptInstruction = "Effort MAX : analyse approfondie sous plusieurs angles, identifie les limites, hypothèses et contre-exemples avant de conclure."
    ),
    ULTRA(
        id = "ultra",
        labelFr = "Ultra",
        shortFr = "Ultra",
        rank = 5,
        promptInstruction = "Effort ULTRA : traitement le plus complet possible avec plan structuré, vérification croisée de chaque étape et synthèse finale critique."
    );

    companion object {
        fun fromId(raw: String?): EffortLevel =
            entries.firstOrNull { it.id.equals(raw, ignoreCase = true) } ?: MEDIUM
    }
}

enum class ResponseStyle(
    val id: String,
    val labelFr: String,
    val descriptionFr: String,
    val promptInstruction: String
) {
    NORMAL(
        id = "normal",
        labelFr = "Normal",
        descriptionFr = "Naturel et équilibré",
        promptInstruction = "Style de réponse : naturel, clair et équilibré."
    ),
    CONCISE(
        id = "concise",
        labelFr = "Concis",
        descriptionFr = "Court et droit au but",
        promptInstruction = "Style de réponse : très concis, va droit au but, listes courtes si utile, pas de bavardage."
    ),
    DETAILED(
        id = "detailed",
        labelFr = "Détaillé",
        descriptionFr = "Complet et nuancé",
        promptInstruction = "Style de réponse : détaillé, structuré avec sous-titres, exemples concrets et nuances."
    ),
    PEDAGOGICAL(
        id = "pedagogical",
        labelFr = "Pédagogue",
        descriptionFr = "Explique étape par étape",
        promptInstruction = "Style de réponse : pédagogue, explique simplement étape par étape avec analogies concrètes et petit résumé final."
    );

    companion object {
        fun fromId(raw: String?): ResponseStyle =
            entries.firstOrNull { it.id.equals(raw, ignoreCase = true) } ?: NORMAL
    }
}

@Keep
@IgnoreExtraProperties
data class ModelConfig(
    @DocumentId val id: String = "",
    val name: String = "",
    val shortName: String = "",
    val version: String = "",
    val specialty: String = "",
    val description: String = "",
    val systemPrompt: String = "",
    val free: Boolean = false,
    val maxEffort: String = "medium",
    val order: Long = 1L,
    val geminiModel: String = "gemini-3.5-flash-lite",
    val fallbackModel: String = "gemini-3.5-flash-lite",
    val defaultWebSearch: Boolean = false,
    val codeTag: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val maxEffortLevel: EffortLevel
        get() = EffortLevel.fromId(maxEffort)

    fun allowedEfforts(): List<EffortLevel> =
        EffortLevel.entries.filter { it.rank <= maxEffortLevel.rank }

    fun clampEffort(effort: EffortLevel): EffortLevel =
        if (effort.rank <= maxEffortLevel.rank) effort else maxEffortLevel
}

object DefaultModelsCatalog {
    val models: List<ModelConfig> = listOf(
        ModelConfig(
            id = "flash",
            name = "Skwid Flash 1.1",
            shortName = "Flash 1.1",
            version = "1.1",
            specialty = "Rapide et clair pour le quotidien",
            description = "Réponses rapides, directes et légères pour les questions de tous les jours.",
            systemPrompt = "Tu es Skwid Flash 1.1. Ta spécialité est la rapidité et la clarté au quotidien. Va à l'essentiel avec des phrases simples et utiles.",
            free = true,
            maxEffort = "medium",
            order = 1L,
            geminiModel = "gemini-3.5-flash-lite",
            fallbackModel = "gemini-4-hydrogen",
            defaultWebSearch = false,
            codeTag = ""
        ),
        ModelConfig(
            id = "muse",
            name = "Skwid Muse 2.2",
            shortName = "Muse 2.2",
            version = "2.2",
            specialty = "Écriture, créativité et idées vidéo",
            description = "Conçu pour rédiger, trouver des angles créatifs, des scénarios et des concepts vidéo complets.",
            systemPrompt = "Tu es Skwid Muse 2.2. Ta spécialité est la créativité, l'écriture soignée, le storytelling, les scénarios et les idées de contenu vidéo. Sois original, vivant et structuré.",
            free = false,
            maxEffort = "high",
            order = 2L,
            geminiModel = "gemini-4-hydrogen",
            fallbackModel = "gemini-3.5-flash-lite",
            defaultWebSearch = false,
            codeTag = "MUSE"
        ),
        ModelConfig(
            id = "code",
            name = "Skwid Code 3.3",
            shortName = "Code 3.3",
            version = "3.3",
            specialty = "Programmation, débogage et revue",
            description = "Spécialisé pour écrire, corriger, expliquer, convertir et relire du code propre.",
            systemPrompt = "Tu es Skwid Code 3.3. Ta spécialité est l'ingénierie logicielle. Fournis du code propre, sûr, commenté avec sobriété, en blocs Markdown avec le langage précisé, et explique les causes racines en cas de bug.",
            free = false,
            maxEffort = "high",
            order = 3L,
            geminiModel = "gemini-4-hydrogen",
            fallbackModel = "gemini-3.5-flash-lite",
            defaultWebSearch = false,
            codeTag = "CODE"
        ),
        ModelConfig(
            id = "scout",
            name = "Skwid Scout 4.4",
            shortName = "Scout 4.4",
            version = "4.4",
            specialty = "Recherche web, actualité et sources",
            description = "Privilégie la vérification des faits, l'actualité récente et la citation des sources.",
            systemPrompt = "Tu es Skwid Scout 4.4. Ta spécialité est la recherche factuelle et l'actualité. Vérifie les faits, distingue clairement les certitudes des incertitudes, et cite tes sources dès que la recherche web est active.",
            free = false,
            maxEffort = "high",
            order = 4L,
            geminiModel = "gemini-4-hydrogen",
            fallbackModel = "gemini-3.5-flash-lite",
            defaultWebSearch = true,
            codeTag = "SCOUT"
        ),
        ModelConfig(
            id = "abyss",
            name = "Skwid Abyss 5.5",
            shortName = "Abyss 5.5",
            version = "5.5",
            specialty = "Raisonnement profond et analyses longues",
            description = "Seul modèle capable des efforts Max et Ultra pour les problèmes complexes.",
            systemPrompt = "Tu es Skwid Abyss 5.5. Ta spécialité est le raisonnement profond, la résolution de problèmes complexes, l'analyse critique et les synthèses exigeantes. Décompose méthodiquement chaque problème et vérifie tes conclusions.",
            free = false,
            maxEffort = "ultra",
            order = 5L,
            geminiModel = "gemini-4-hydrogen",
            fallbackModel = "gemini-3.5-flash-lite",
            defaultWebSearch = false,
            codeTag = "ABYSS"
        )
    )

    fun byId(id: String): ModelConfig =
        models.firstOrNull { it.id == id } ?: models.first()

    fun byCodeTag(tag: String): ModelConfig? =
        models.firstOrNull { it.codeTag.equals(tag, ignoreCase = true) && !it.free }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val photoUrl: String = "",
    val responseStyle: String = "normal",
    val defaultEffort: String = "medium",
    val defaultModelId: String = "flash",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Conversation(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "Nouvelle conversation",
    val modelId: String = "flash",
    val effort: String = "medium",
    val lastMessagePreview: String = "",
    val messageCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class WebSource(
    val title: String,
    val url: String
) {
    fun encode(): String = "${title.replace("||", " ")}||$url"

    companion object {
        fun decode(raw: String): WebSource? {
            val parts = raw.split("||", limit = 2)
            return if (parts.size == 2 && parts[1].startsWith("http")) {
                WebSource(parts[0].ifBlank { parts[1] }, parts[1])
            } else if (raw.startsWith("http")) {
                WebSource(raw, raw)
            } else null
        }
    }
}

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val userId: String = "",
    val role: String = "user",
    val text: String = "",
    val modelId: String = "flash",
    val effort: String = "medium",
    val webSearchUsed: Boolean = false,
    val sources: List<String> = emptyList(),
    val hasImage: Boolean = false,
    val imagePrompt: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    fun decodedSources(): List<WebSource> = sources.mapNotNull { WebSource.decode(it) }
}

@Keep
@IgnoreExtraProperties
data class UnlockedModel(
    @DocumentId val id: String = "",
    val userId: String = "",
    val modelId: String = "",
    val codeId: String = "",
    @ServerTimestamp val unlockedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AccessCode(
    @DocumentId val id: String = "",
    val modelId: String = "",
    val modelTag: String = "",
    val used: Boolean = false,
    val usedBy: String = "",
    val usedByEmail: String = "",
    @ServerTimestamp val usedAt: Timestamp? = null,
    val createdBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DailyUsage(
    @DocumentId val id: String = "",
    val userId: String = "",
    val dayKey: String = "",
    val totalMessages: Long = 0L,
    val flashMessages: Long = 0L,
    val museMessages: Long = 0L,
    val codeMessages: Long = 0L,
    val scoutMessages: Long = 0L,
    val abyssMessages: Long = 0L,
    val imagesGenerated: Long = 0L,
    @ServerTimestamp val lastMessageAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun countForModel(modelId: String): Long = when (modelId) {
        "flash" -> flashMessages
        "muse" -> museMessages
        "code" -> codeMessages
        "scout" -> scoutMessages
        "abyss" -> abyssMessages
        else -> flashMessages
    }
}

@Keep
@IgnoreExtraProperties
data class SecurityTracker(
    @DocumentId val id: String = "",
    val userId: String = "",
    val failedAttempts: Long = 0L,
    val windowStartMs: Long = 0L,
    val lockedUntilMs: Long = 0L,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ConnectorState(
    @DocumentId val id: String = "",
    val userId: String = "",
    val connectorId: String = "",
    val enabled: Boolean = false,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

enum class AppScreen {
    CHAT,
    VOICE_CALL,
    FUNCTIONS,
    SETTINGS,
    CONNECTORS,
    ADMIN_CODES
}
