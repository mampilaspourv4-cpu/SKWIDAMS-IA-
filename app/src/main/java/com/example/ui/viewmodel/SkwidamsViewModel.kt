package com.example.ui.viewmodel

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.AppConfig
import com.example.core.QuotaConfig
import com.example.core.userFriendlyFirestoreError
import com.example.data.CodeRedeemResult
import com.example.data.GeminiService
import com.example.data.ImageGenResult
import com.example.data.SkwidamsRepository
import com.example.data.VoiceService
import com.example.domain.AccessCode
import com.example.domain.AppScreen
import com.example.domain.ChatMessage
import com.example.domain.Conversation
import com.example.domain.DailyUsage
import com.example.domain.DefaultModelsCatalog
import com.example.domain.EffortLevel
import com.example.domain.GuidedFunction
import com.example.domain.ModelConfig
import com.example.domain.ResponseStyle
import com.example.domain.UiState
import com.example.domain.UserProfile
import com.example.domain.WebSource
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface CodeSheetState {
    data object Idle : CodeSheetState
    data object Checking : CodeSheetState
    data class Error(val messageFr: String, val shakeNonce: Int) : CodeSheetState
    data class Success(val modelName: String) : CodeSheetState
}

enum class VoiceCallStatus(val labelFr: String) {
    IDLE("Prêt"),
    LISTENING("J'écoute"),
    THINKING("Je réfléchis"),
    SPEAKING("Je parle"),
    MUTED("Micro coupé")
}

class SkwidamsViewModel(
    private val repository: SkwidamsRepository,
    private val geminiService: GeminiService,
    val voiceService: VoiceService,
    private val currentUserId: String,
    private val firebaseUser: FirebaseUser
) : ViewModel() {

    val isAdmin: Boolean = AppConfig.isVerifiedAdmin(firebaseUser)
    val isWebSearchAvailable: Boolean = geminiService.isWebSearchSupported
    val isImageGenerationAvailable: Boolean = geminiService.isImageGenerationSupported

    // Navigation simple par état (avec BackHandler sur tous les sous-écrans)
    private val _currentScreen = MutableStateFlow(AppScreen.CHAT)
    val currentScreen: StateFlow<AppScreen> = _currentScreen.asStateFlow()

    // Événements Snackbar
    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events: SharedFlow<String> = _events.asSharedFlow()

    // Flux Firestore
    val profileState: StateFlow<UiState<UserProfile?>> = repository.observeUserProfile(currentUserId)
        .map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
        .catch { err -> emitErrorOrRethrow(err, "Impossible de charger le profil.") }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val models: StateFlow<List<ModelConfig>> = repository.observeModels(currentUserId)
        .catch { emit(DefaultModelsCatalog.models) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), DefaultModelsCatalog.models)

    val unlockedModelIds: StateFlow<Set<String>> = repository.observeUnlockedModels(currentUserId)
        .catch { emit(emptySet()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptySet())

    val conversationsState: StateFlow<UiState<List<Conversation>>> =
        repository.observeConversations(currentUserId)
            .map<List<Conversation>, UiState<List<Conversation>>> { UiState.Success(it) }
            .catch { err -> emitErrorOrRethrow(err, "Impossible de charger l'historique.") }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val todayUsage: StateFlow<DailyUsage?> = repository.observeTodayUsage(currentUserId)
        .catch { emit(null) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val connectorsEnabled: StateFlow<Map<String, Boolean>> =
        repository.observeConnectors(currentUserId)
            .catch { emit(emptyMap()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyMap())

    // Admin only codes stream
    val adminCodesState: StateFlow<UiState<List<AccessCode>>> = if (isAdmin) {
        repository.observeAllAccessCodes(currentUserId)
            .map<List<AccessCode>, UiState<List<AccessCode>>> { UiState.Success(it) }
            .catch { err -> emitErrorOrRethrow(err, "Impossible de charger les codes.") }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)
    } else {
        MutableStateFlow(UiState.Error("Accès réservé à l'administrateur."))
    }

    // Conversation active & messages
    private val _activeConversationId = MutableStateFlow<String?>(null)
    val activeConversationId: StateFlow<String?> = _activeConversationId.asStateFlow()

    private val _messagesState = MutableStateFlow<UiState<List<ChatMessage>>>(UiState.Success(emptyList()))
    val messagesState: StateFlow<UiState<List<ChatMessage>>> = _messagesState.asStateFlow()
    private var messagesJob: Job? = null

    // Composer state
    private val _inputText = MutableStateFlow("")
    val inputText: StateFlow<String> = _inputText.asStateFlow()

    private val _selectedModelId = MutableStateFlow("flash")
    val selectedModelId: StateFlow<String> = _selectedModelId.asStateFlow()

    private val _selectedEffort = MutableStateFlow(EffortLevel.MEDIUM)
    val selectedEffort: StateFlow<EffortLevel> = _selectedEffort.asStateFlow()

    private val _webSearchEnabled = MutableStateFlow(false)
    val webSearchEnabled: StateFlow<Boolean> = _webSearchEnabled.asStateFlow()

    private val _imageModeEnabled = MutableStateFlow(false)
    val imageModeEnabled: StateFlow<Boolean> = _imageModeEnabled.asStateFlow()

    // Streaming & génération
    private val _isGenerating = MutableStateFlow(false)
    val isGenerating: StateFlow<Boolean> = _isGenerating.asStateFlow()

    private val _isWaitingFirstToken = MutableStateFlow(false)
    val isWaitingFirstToken: StateFlow<Boolean> = _isWaitingFirstToken.asStateFlow()

    private val _streamingText = MutableStateFlow("")
    val streamingText: StateFlow<String> = _streamingText.asStateFlow()

    private val _streamingSources = MutableStateFlow<List<WebSource>>(emptyList())
    val streamingSources: StateFlow<List<WebSource>> = _streamingSources.asStateFlow()

    private val _isGeneratingImage = MutableStateFlow(false)
    val isGeneratingImage: StateFlow<Boolean> = _isGeneratingImage.asStateFlow()

    private val _generatedBitmaps = MutableStateFlow<Map<String, Bitmap>>(emptyMap())
    val generatedBitmaps: StateFlow<Map<String, Bitmap>> = _generatedBitmaps.asStateFlow()

    private val _chatError = MutableStateFlow<String?>(null)
    val chatError: StateFlow<String?> = _chatError.asStateFlow()

    private var activeGenerationJob: Job? = null
    private var lastSentAtMs: Long = 0L

    // Modèles & code sheets
    private val _showModelSheet = MutableStateFlow(false)
    val showModelSheet: StateFlow<Boolean> = _showModelSheet.asStateFlow()

    private val _showEffortSheet = MutableStateFlow(false)
    val showEffortSheet: StateFlow<Boolean> = _showEffortSheet.asStateFlow()

    private val _showCodeSheet = MutableStateFlow(false)
    val showCodeSheet: StateFlow<Boolean> = _showCodeSheet.asStateFlow()

    private val _codeSheetTargetModel = MutableStateFlow<ModelConfig?>(null)
    val codeSheetTargetModel: StateFlow<ModelConfig?> = _codeSheetTargetModel.asStateFlow()

    private val _codeSheetState = MutableStateFlow<CodeSheetState>(CodeSheetState.Idle)
    val codeSheetState: StateFlow<CodeSheetState> = _codeSheetState.asStateFlow()

    private val _justUnlockedModelId = MutableStateFlow<String?>(null)
    val justUnlockedModelId: StateFlow<String?> = _justUnlockedModelId.asStateFlow()

    // Appel vocal
    private val _voiceCallStatus = MutableStateFlow(VoiceCallStatus.IDLE)
    val voiceCallStatus: StateFlow<VoiceCallStatus> = _voiceCallStatus.asStateFlow()

    private val _voiceMicMuted = MutableStateFlow(false)
    val voiceMicMuted: StateFlow<Boolean> = _voiceMicMuted.asStateFlow()

    private val _voiceLastReply = MutableStateFlow("")
    val voiceLastReply: StateFlow<String> = _voiceLastReply.asStateFlow()

    private val _isDictating = MutableStateFlow(false)
    val isDictating: StateFlow<Boolean> = _isDictating.asStateFlow()

    init {
        viewModelScope.launch {
            repository.ensureUserProfile(firebaseUser)
            if (isAdmin) {
                repository.seedDefaultModelsIfAdmin()
            }
        }
        // Applique les préférences par défaut au chargement du profil (une seule fois)
        viewModelScope.launch {
            var appliedDefaults = false
            profileState.collect { state ->
                if (!appliedDefaults && state is UiState.Success && state.data != null) {
                    val profile = state.data
                    _selectedEffort.value = EffortLevel.fromId(profile.defaultEffort)
                    val preferred = profile.defaultModelId
                    if (preferred == "flash" || unlockedModelIds.value.contains(preferred)) {
                        _selectedModelId.value = preferred
                    }
                    appliedDefaults = true
                }
            }
        }
    }

    private fun currentModel(): ModelConfig =
        models.value.firstOrNull { it.id == _selectedModelId.value } ?: DefaultModelsCatalog.byId("flash")

    private fun currentStyle(): ResponseStyle {
        val raw = (profileState.value as? UiState.Success)?.data?.responseStyle
        return ResponseStyle.fromId(raw)
    }

    fun isModelUnlocked(model: ModelConfig): Boolean =
        model.free || unlockedModelIds.value.contains(model.id)

    fun displayGreetingName(): String {
        val profileName = (profileState.value as? UiState.Success)?.data?.displayName?.trim().orEmpty()
        if (profileName.isNotEmpty()) return profileName
        val authName = firebaseUser.displayName?.trim().orEmpty()
        if (authName.isNotEmpty()) return authName
        return firebaseUser.email?.substringBefore("@").orEmpty().ifBlank { "vous" }
    }

    // --- NAVIGATION ---

    fun navigateTo(screen: AppScreen) {
        if (screen == AppScreen.ADMIN_CODES && !isAdmin) return
        if (_currentScreen.value == AppScreen.VOICE_CALL && screen != AppScreen.VOICE_CALL) {
            stopVoiceCall()
        }
        _currentScreen.value = screen
    }

    fun navigateBack() {
        if (_currentScreen.value == AppScreen.VOICE_CALL) {
            stopVoiceCall()
        }
        _currentScreen.value = AppScreen.CHAT
    }

    // --- SAISIE & OUTILS ---

    fun onInputChanged(value: String) {
        _inputText.value = value.take(QuotaConfig.MAX_MESSAGE_LENGTH)
        _chatError.value = null
    }

    fun toggleWebSearch() {
        if (!isWebSearchAvailable) return
        _webSearchEnabled.value = !_webSearchEnabled.value
        if (_webSearchEnabled.value) {
            _imageModeEnabled.value = false
        }
    }

    fun toggleImageMode() {
        if (!isImageGenerationAvailable) return
        _imageModeEnabled.value = !_imageModeEnabled.value
        if (_imageModeEnabled.value) {
            _webSearchEnabled.value = false
        }
    }

    fun openModelSheet() {
        _showModelSheet.value = true
    }

    fun dismissModelSheet() {
        _showModelSheet.value = false
    }

    fun openEffortSheet() {
        _showEffortSheet.value = true
    }

    fun dismissEffortSheet() {
        _showEffortSheet.value = false
    }

    fun selectModel(model: ModelConfig) {
        if (!isModelUnlocked(model)) {
            _showModelSheet.value = false
            openCodeSheet(model)
            return
        }
        _selectedModelId.value = model.id
        _selectedEffort.value = model.clampEffort(_selectedEffort.value)
        if (model.defaultWebSearch && isWebSearchAvailable) {
            _webSearchEnabled.value = true
            _imageModeEnabled.value = false
        }
        _showModelSheet.value = false
    }

    fun selectEffort(effort: EffortLevel) {
        val clamped = currentModel().clampEffort(effort)
        _selectedEffort.value = clamped
        _showEffortSheet.value = false
    }

    fun clearJustUnlockedHalo() {
        _justUnlockedModelId.value = null
    }

    // --- CODES D'ACCÈS ---

    fun openCodeSheet(targetModel: ModelConfig? = null) {
        _codeSheetTargetModel.value = targetModel
        _codeSheetState.value = CodeSheetState.Idle
        _showCodeSheet.value = true
    }

    fun dismissCodeSheet() {
        _showCodeSheet.value = false
        _codeSheetState.value = CodeSheetState.Idle
    }

    fun submitAccessCode(rawCode: String) {
        if (_codeSheetState.value is CodeSheetState.Checking) return
        viewModelScope.launch {
            _codeSheetState.value = CodeSheetState.Checking
            when (val result = repository.redeemAccessCode(currentUserId, rawCode)) {
                is CodeRedeemResult.Success -> {
                    _selectedModelId.value = result.model.id
                    _selectedEffort.value = result.model.clampEffort(_selectedEffort.value)
                    if (result.model.defaultWebSearch && isWebSearchAvailable) {
                        _webSearchEnabled.value = true
                    }
                    _justUnlockedModelId.value = result.model.id
                    _codeSheetState.value = CodeSheetState.Success(result.model.name)
                    _events.tryEmit("${result.model.name} est débloqué pour toujours !")
                }
                is CodeRedeemResult.Invalid -> {
                    val prevNonce = (_codeSheetState.value as? CodeSheetState.Error)?.shakeNonce ?: 0
                    _codeSheetState.value = CodeSheetState.Error(result.messageFr, prevNonce + 1)
                }
                is CodeRedeemResult.LockedOut -> {
                    val prevNonce = (_codeSheetState.value as? CodeSheetState.Error)?.shakeNonce ?: 0
                    _codeSheetState.value = CodeSheetState.Error(
                        "Trop d'essais. Réessayez dans ${result.remainingMinutes} min.",
                        prevNonce + 1
                    )
                }
            }
        }
    }

    // --- CONVERSATIONS ---

    fun startNewConversation() {
        stopGeneration()
        messagesJob?.cancel()
        _activeConversationId.value = null
        _messagesState.value = UiState.Success(emptyList())
        _chatError.value = null
        _currentScreen.value = AppScreen.CHAT
    }

    fun openConversation(conv: Conversation) {
        stopGeneration()
        _activeConversationId.value = conv.id
        if (conv.modelId == "flash" || unlockedModelIds.value.contains(conv.modelId)) {
            _selectedModelId.value = conv.modelId
        }
        _selectedEffort.value = currentModel().clampEffort(EffortLevel.fromId(conv.effort))
        _chatError.value = null
        _currentScreen.value = AppScreen.CHAT
        observeActiveMessages(conv.id)
    }

    private fun observeActiveMessages(convId: String) {
        messagesJob?.cancel()
        _messagesState.value = UiState.Loading
        messagesJob = viewModelScope.launch {
            repository.observeMessages(currentUserId, convId)
                .map<List<ChatMessage>, UiState<List<ChatMessage>>> { UiState.Success(it) }
                .catch { err -> emitErrorOrRethrow(err, "Impossible de charger les messages.") }
                .collect { state -> _messagesState.value = state }
        }
    }

    fun renameConversation(convId: String, newTitle: String) {
        viewModelScope.launch {
            val res = repository.renameConversation(currentUserId, convId, newTitle)
            if (res.isSuccess) {
                _events.tryEmit("Conversation renommée.")
            } else {
                _events.tryEmit(res.exceptionOrNull()?.let(::userFriendlyFirestoreError) ?: "Erreur de renommage.")
            }
        }
    }

    fun deleteConversation(convId: String) {
        viewModelScope.launch {
            val res = repository.deleteConversationCascade(currentUserId, convId)
            if (res.isSuccess) {
                if (_activeConversationId.value == convId) {
                    startNewConversation()
                }
                _events.tryEmit("Conversation supprimée.")
            } else {
                _events.tryEmit("Impossible de supprimer la conversation.")
            }
        }
    }

    // --- ENVOI DE MESSAGE / IMAGE ---

    fun sendMessage(overridePrompt: String? = null, fromVoiceCall: Boolean = false, onVoiceReply: ((String) -> Unit)? = null) {
        val prompt = (overridePrompt ?: _inputText.value).trim()
        if (prompt.isEmpty()) return
        if (_isGenerating.value || _isGeneratingImage.value) return

        // Limite de longueur
        if (prompt.length > QuotaConfig.MAX_MESSAGE_LENGTH) {
            _chatError.value = "Message trop long (${QuotaConfig.MAX_MESSAGE_LENGTH} caractères max)."
            return
        }

        // Anti-spam 2s
        val now = System.currentTimeMillis()
        if (!fromVoiceCall && now - lastSentAtMs < QuotaConfig.MIN_MESSAGE_INTERVAL_MS) {
            _chatError.value = "Patientez 2 secondes entre deux messages."
            return
        }

        val model = currentModel()
        if (!isModelUnlocked(model)) {
            openCodeSheet(model)
            return
        }

        val usage = todayUsage.value
        val useImageMode = !fromVoiceCall && _imageModeEnabled.value
        if (useImageMode) {
            val imgCount = usage?.imagesGenerated ?: 0L
            if (imgCount >= QuotaConfig.MAX_IMAGES_PER_DAY) {
                _chatError.value = "Limite quotidienne atteinte (${QuotaConfig.MAX_IMAGES_PER_DAY} images/jour). Elle revient demain."
                return
            }
        } else {
            val limit = if (model.free) QuotaConfig.MAX_MESSAGES_FLASH_PER_DAY else QuotaConfig.MAX_MESSAGES_UNLOCKED_PER_DAY
            val used = usage?.countForModel(model.id) ?: 0L
            if (used >= limit) {
                _chatError.value = "Limite quotidienne atteinte pour ${model.shortName} ($limit messages/jour). Elle revient demain."
                return
            }
        }

        lastSentAtMs = now
        if (overridePrompt == null) _inputText.value = ""
        _chatError.value = null

        val activeModel = model
        val activeEffort = activeModel.clampEffort(_selectedEffort.value)
        val useWeb = !useImageMode && !fromVoiceCall && _webSearchEnabled.value

        activeGenerationJob = viewModelScope.launch {
            try {
                val convId = _activeConversationId.value ?: run {
                    val createRes = repository.createConversation(
                        userId = currentUserId,
                        title = prompt.take(40).ifBlank { "Nouvelle conversation" },
                        modelId = activeModel.id,
                        effort = activeEffort
                    )
                    val newId = createRes.getOrElse {
                        _chatError.value = userFriendlyFirestoreError(it)
                        return@launch
                    }
                    _activeConversationId.value = newId
                    observeActiveMessages(newId)
                    newId
                }
                val existingCount = (_messagesState.value as? UiState.Success)?.data?.size ?: 0
                val shouldAutoTitle = existingCount == 0

                // Historique récent avant ce message
                val historyPairs = (_messagesState.value as? UiState.Success)?.data
                    .orEmpty()
                    .takeLast(QuotaConfig.MAX_CONTEXT_MESSAGES)
                    .map { it.role to it.text }

                // Enregistre le message utilisateur
                repository.addMessage(
                    userId = currentUserId,
                    convId = convId,
                    role = "user",
                    text = prompt,
                    modelId = activeModel.id,
                    effort = activeEffort,
                    webSearchUsed = useWeb
                )

                if (useImageMode) {
                    _isGeneratingImage.value = true
                    _imageModeEnabled.value = false
                    when (val imgResult = geminiService.generateImage(prompt)) {
                        is ImageGenResult.Success -> {
                            repository.incrementImageUsage(currentUserId)
                            val savedMsgRes = repository.addMessage(
                                userId = currentUserId,
                                convId = convId,
                                role = "model",
                                text = "Image générée pour : « $prompt »",
                                modelId = activeModel.id,
                                effort = activeEffort,
                                hasImage = true,
                                imagePrompt = prompt
                            )
                            savedMsgRes.getOrNull()?.let { msgId ->
                                _generatedBitmaps.value = _generatedBitmaps.value + (msgId to imgResult.bitmap)
                            }
                        }
                        is ImageGenResult.Error -> {
                            _chatError.value = imgResult.messageFr
                        }
                    }
                    _isGeneratingImage.value = false
                } else {
                    _isGenerating.value = true
                    _isWaitingFirstToken.value = true
                    _streamingText.value = ""
                    _streamingSources.value = emptyList()

                    val connectorsSummary = connectorsEnabled.value
                        .filterValues { it }.keys
                        .joinToString(", ")
                        .takeIf { it.isNotBlank() }

                    val buffer = StringBuilder()
                    val collectedSources = linkedMapOf<String, WebSource>()
                    geminiService.streamChatReply(
                        modelConfig = activeModel,
                        requestedEffort = activeEffort,
                        style = currentStyle(),
                        history = historyPairs,
                        userPrompt = prompt,
                        webSearchEnabled = useWeb,
                        isVoiceCall = fromVoiceCall,
                        enabledConnectorsSummary = connectorsSummary
                    ).collect { chunk ->
                        if (chunk.deltaText.isNotEmpty()) {
                            _isWaitingFirstToken.value = false
                            buffer.append(chunk.deltaText)
                            _streamingText.value = buffer.toString()
                        }
                        if (chunk.sources.isNotEmpty()) {
                            chunk.sources.forEach { collectedSources[it.url] = it }
                            _streamingSources.value = collectedSources.values.toList()
                        }
                    }

                    val finalText = buffer.toString().trim()
                    if (finalText.isNotEmpty()) {
                        repository.incrementMessageUsage(currentUserId, activeModel.id)
                        repository.addMessage(
                            userId = currentUserId,
                            convId = convId,
                            role = "model",
                            text = finalText,
                            modelId = activeModel.id,
                            effort = activeEffort,
                            webSearchUsed = useWeb,
                            sources = collectedSources.values.map { it.encode() }
                        )
                        onVoiceReply?.invoke(finalText)
                    } else {
                        _chatError.value = "Le modèle a renvoyé une réponse vide."
                    }
                }

                // Titre automatique après le premier échange
                if (shouldAutoTitle) {
                    launch {
                        val title = geminiService.generateConversationTitle(prompt)
                        repository.renameConversation(currentUserId, convId, title)
                    }
                }
            } catch (e: CancellationException) {
                // Arrêt volontaire ou changement d'écran
                throw e
            } catch (e: Exception) {
                Log.e("SkwidamsVM", "Generation error", e)
                val msg = geminiService.userFriendlyAiError(e)
                _chatError.value = msg
                if (fromVoiceCall) onVoiceReply?.invoke(msg)
            } finally {
                _isGenerating.value = false
                _isWaitingFirstToken.value = false
                _isGeneratingImage.value = false
                _streamingText.value = ""
                _streamingSources.value = emptyList()
            }
        }
    }

    fun stopGeneration() {
        activeGenerationJob?.cancel()
        activeGenerationJob = null
        _isGenerating.value = false
        _isWaitingFirstToken.value = false
        _isGeneratingImage.value = false
        _streamingText.value = ""
        _streamingSources.value = emptyList()
    }

    // --- ENREGISTREMENT D'IMAGE (ZERO-PERMISSION MediaStore) ---

    fun saveBitmapToGallery(context: Context, bitmap: Bitmap) {
        viewModelScope.launch {
            try {
                val filename = "SKWIDAMS_${System.currentTimeMillis()}.png"
                val contentValues = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, filename)
                    put(MediaStore.MediaColumns.MIME_TYPE, "image/png")
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/SKWIDAMS IA")
                        put(MediaStore.MediaColumns.IS_PENDING, 1)
                    }
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, contentValues)
                    ?: throw IllegalStateException("Impossible de créer le fichier image.")
                resolver.openOutputStream(uri)?.use { out ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    contentValues.clear()
                    contentValues.put(MediaStore.MediaColumns.IS_PENDING, 0)
                    resolver.update(uri, contentValues, null, null)
                }
                _events.tryEmit("Image enregistrée dans votre galerie.")
            } catch (e: Exception) {
                Log.e("SkwidamsVM", "Failed to save bitmap", e)
                _events.tryEmit("Impossible d'enregistrer l'image.")
            }
        }
    }

    // --- FONCTIONS GUIDÉES ---

    fun applyGuidedFunction(fn: GuidedFunction) {
        if (fn.openVoiceCall) {
            navigateTo(AppScreen.VOICE_CALL)
            return
        }
        val recommended = models.value.firstOrNull { it.id == fn.recommendedModelId }
        if (recommended != null && isModelUnlocked(recommended)) {
            _selectedModelId.value = recommended.id
            _selectedEffort.value = recommended.clampEffort(_selectedEffort.value)
        }
        _webSearchEnabled.value = fn.enableWebSearch && isWebSearchAvailable
        _imageModeEnabled.value = fn.enableImageMode && isImageGenerationAvailable
        _inputText.value = fn.promptTemplate
        _currentScreen.value = AppScreen.CHAT
        if (recommended != null && !isModelUnlocked(recommended)) {
            _events.tryEmit("Modèle conseillé : ${recommended.shortName} (verrouillé — vous pouvez utiliser ${currentModel().shortName} ou débloquer avec un code).")
        }
    }

    // --- VOIX (APPEL VOCAL, DICTÉE, LECTURE) ---

    fun startDictation() {
        voiceService.clearError()
        _isDictating.value = true
        voiceService.startListening(
            onFinalResult = { text ->
                _isDictating.value = false
                val current = _inputText.value
                _inputText.value = if (current.isBlank()) text else "$current $text"
            },
            onErrorMessage = { msg ->
                _isDictating.value = false
                _events.tryEmit(msg)
            }
        )
    }

    fun stopDictation() {
        voiceService.stopListening()
        _isDictating.value = false
    }

    fun readAloud(text: String) {
        if (voiceService.isSpeaking.value) {
            voiceService.stopSpeaking()
        } else {
            voiceService.speak(text)
        }
    }

    fun startVoiceCallTurn() {
        if (_voiceMicMuted.value) {
            _voiceCallStatus.value = VoiceCallStatus.MUTED
            return
        }
        voiceService.clearError()
        _voiceCallStatus.value = VoiceCallStatus.LISTENING
        voiceService.startListening(
            onFinalResult = { spokenText ->
                _voiceCallStatus.value = VoiceCallStatus.THINKING
                sendMessage(overridePrompt = spokenText, fromVoiceCall = true) { reply ->
                    _voiceLastReply.value = reply
                    _voiceCallStatus.value = VoiceCallStatus.SPEAKING
                    voiceService.speak(reply) {
                        if (_currentScreen.value == AppScreen.VOICE_CALL && !_voiceMicMuted.value) {
                            _voiceCallStatus.value = VoiceCallStatus.IDLE
                        }
                    }
                }
            },
            onErrorMessage = { _ ->
                _voiceCallStatus.value = VoiceCallStatus.IDLE
            }
        )
    }

    fun toggleVoiceMute() {
        val next = !_voiceMicMuted.value
        _voiceMicMuted.value = next
        if (next) {
            voiceService.stopListening()
            _voiceCallStatus.value = VoiceCallStatus.MUTED
        } else {
            _voiceCallStatus.value = VoiceCallStatus.IDLE
        }
    }

    fun stopVoiceCall() {
        voiceService.stopListening()
        voiceService.stopSpeaking()
        _voiceMicMuted.value = false
        _voiceCallStatus.value = VoiceCallStatus.IDLE
        _voiceLastReply.value = ""
    }

    // --- PARAMÈTRES ---

    fun saveSettings(
        displayName: String,
        style: ResponseStyle,
        defaultEffort: EffortLevel,
        defaultModelId: String,
        onComplete: (Boolean) -> Unit
    ) {
        viewModelScope.launch {
            val safeModel = if (defaultModelId == "flash" || unlockedModelIds.value.contains(defaultModelId)) {
                defaultModelId
            } else "flash"
            val res = repository.updateUserSettings(
                userId = currentUserId,
                displayName = displayName,
                responseStyle = style.id,
                defaultEffort = defaultEffort.id,
                defaultModelId = safeModel
            )
            if (res.isSuccess) {
                _selectedEffort.value = currentModel().clampEffort(defaultEffort)
                _events.tryEmit("Paramètres enregistrés avec succès.")
                onComplete(true)
            } else {
                _events.tryEmit("Impossible d'enregistrer les paramètres.")
                onComplete(false)
            }
        }
    }

    // --- CONNECTEURS ---

    fun toggleConnector(connectorId: String, enabled: Boolean) {
        viewModelScope.launch {
            val res = repository.setConnectorEnabled(currentUserId, connectorId, enabled)
            if (res.isSuccess) {
                _events.tryEmit(
                    if (enabled) "Connecteur activé (lecture seule — aucun jeton stocké)."
                    else "Connecteur déconnecté."
                )
            } else {
                _events.tryEmit("Impossible de modifier le connecteur.")
            }
        }
    }

    // --- ADMIN CODES ---

    fun generateAdminCodes(modelId: String, quantity: Int, onResult: (List<String>?, String?) -> Unit) {
        viewModelScope.launch {
            val res = repository.generateAccessCodesBatch(modelId, quantity)
            res.onSuccess { codes ->
                _events.tryEmit("${codes.size} code(s) généré(s).")
                onResult(codes, null)
            }.onFailure { err ->
                onResult(null, userFriendlyFirestoreError(err))
            }
        }
    }

    private suspend fun <T> kotlinx.coroutines.flow.FlowCollector<UiState<T>>.emitErrorOrRethrow(
        error: Throwable,
        fallbackMessage: String
    ) {
        val fsError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (fsError == null && error is CancellationException) throw error
        emit(UiState.Error(fsError?.let(::userFriendlyFirestoreError) ?: fallbackMessage))
    }

    override fun onCleared() {
        super.onCleared()
        stopGeneration()
        voiceService.release()
    }
}
