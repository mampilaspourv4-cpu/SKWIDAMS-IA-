package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.core.rememberAnimationsEnabled
import com.example.core.signOutUser
import com.example.data.GeminiService
import com.example.data.SkwidamsRepository
import com.example.data.VoiceService
import com.example.domain.AppScreen
import com.example.domain.DefaultModelsCatalog
import com.example.domain.UiState
import com.example.ui.components.AccessCodeSheet
import com.example.ui.components.EffortSelectorSheet
import com.example.ui.components.ModelSelectorSheet
import com.example.ui.screens.AdminCodesScreen
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.ConnectorsScreen
import com.example.ui.screens.FunctionsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SkwidamsDrawerContent
import com.example.ui.screens.VoiceCallScreen
import com.example.ui.viewmodel.SkwidamsViewModel
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

@Composable
fun SkwidamsAuthenticatedApp(
    firebaseUser: FirebaseUser
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val animationsEnabled = rememberAnimationsEnabled()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: SkwidamsViewModel = viewModel(
        key = firebaseUser.uid,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val dbId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(dbId)
                SkwidamsViewModel(
                    repository = SkwidamsRepository(db),
                    geminiService = GeminiService(),
                    voiceService = VoiceService(app),
                    currentUserId = firebaseUser.uid,
                    firebaseUser = firebaseUser
                )
            }
        }
    )

    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val currentScreen by viewModel.currentScreen.collectAsStateWithLifecycle()
    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val models by viewModel.models.collectAsStateWithLifecycle()
    val unlockedIds by viewModel.unlockedModelIds.collectAsStateWithLifecycle()
    val conversationsState by viewModel.conversationsState.collectAsStateWithLifecycle()
    val activeConvId by viewModel.activeConversationId.collectAsStateWithLifecycle()
    val messagesState by viewModel.messagesState.collectAsStateWithLifecycle()
    val inputText by viewModel.inputText.collectAsStateWithLifecycle()
    val selectedModelId by viewModel.selectedModelId.collectAsStateWithLifecycle()
    val selectedEffort by viewModel.selectedEffort.collectAsStateWithLifecycle()
    val webSearchEnabled by viewModel.webSearchEnabled.collectAsStateWithLifecycle()
    val imageModeEnabled by viewModel.imageModeEnabled.collectAsStateWithLifecycle()
    val isGenerating by viewModel.isGenerating.collectAsStateWithLifecycle()
    val isWaitingFirstToken by viewModel.isWaitingFirstToken.collectAsStateWithLifecycle()
    val streamingText by viewModel.streamingText.collectAsStateWithLifecycle()
    val streamingSources by viewModel.streamingSources.collectAsStateWithLifecycle()
    val isGeneratingImage by viewModel.isGeneratingImage.collectAsStateWithLifecycle()
    val generatedBitmaps by viewModel.generatedBitmaps.collectAsStateWithLifecycle()
    val chatError by viewModel.chatError.collectAsStateWithLifecycle()
    val showModelSheet by viewModel.showModelSheet.collectAsStateWithLifecycle()
    val showEffortSheet by viewModel.showEffortSheet.collectAsStateWithLifecycle()
    val showCodeSheet by viewModel.showCodeSheet.collectAsStateWithLifecycle()
    val codeSheetTargetModel by viewModel.codeSheetTargetModel.collectAsStateWithLifecycle()
    val codeSheetState by viewModel.codeSheetState.collectAsStateWithLifecycle()
    val justUnlockedModelId by viewModel.justUnlockedModelId.collectAsStateWithLifecycle()
    val todayUsage by viewModel.todayUsage.collectAsStateWithLifecycle()
    val connectorsEnabled by viewModel.connectorsEnabled.collectAsStateWithLifecycle()
    val adminCodesState by viewModel.adminCodesState.collectAsStateWithLifecycle()
    val isDictating by viewModel.isDictating.collectAsStateWithLifecycle()
    val voiceCallStatus by viewModel.voiceCallStatus.collectAsStateWithLifecycle()
    val voiceMicMuted by viewModel.voiceMicMuted.collectAsStateWithLifecycle()
    val voiceLastReply by viewModel.voiceLastReply.collectAsStateWithLifecycle()
    val voicePartialText by viewModel.voiceService.partialText.collectAsStateWithLifecycle()
    val voiceError by viewModel.voiceService.voiceError.collectAsStateWithLifecycle()

    val activeModel = models.firstOrNull { it.id == selectedModelId } ?: DefaultModelsCatalog.byId("flash")
    val isModelUnlocked = viewModel.isModelUnlocked(activeModel)
    val profile = (profileState as? UiState.Success)?.data
    val displayName = viewModel.displayGreetingName()

    BackHandler(enabled = drawerState.isOpen) {
        scope.launch { drawerState.close() }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = currentScreen == AppScreen.CHAT,
        drawerContent = {
            SkwidamsDrawerContent(
                displayName = displayName,
                email = firebaseUser.email.orEmpty(),
                photoUrl = firebaseUser.photoUrl?.toString(),
                isAdmin = viewModel.isAdmin,
                conversationsState = conversationsState,
                activeConversationId = activeConvId,
                onNewConversation = {
                    scope.launch { drawerState.close() }
                    viewModel.startNewConversation()
                },
                onOpenConversation = { conv ->
                    scope.launch { drawerState.close() }
                    viewModel.openConversation(conv)
                },
                onRenameConversation = viewModel::renameConversation,
                onDeleteConversation = viewModel::deleteConversation,
                onOpenFunctions = {
                    scope.launch { drawerState.close() }
                    viewModel.navigateTo(AppScreen.FUNCTIONS)
                },
                onOpenAdminCodes = {
                    scope.launch { drawerState.close() }
                    viewModel.navigateTo(AppScreen.ADMIN_CODES)
                },
                onOpenSettings = {
                    scope.launch { drawerState.close() }
                    viewModel.navigateTo(AppScreen.SETTINGS)
                },
                onOpenConnectors = {
                    scope.launch { drawerState.close() }
                    viewModel.navigateTo(AppScreen.CONNECTORS)
                },
                onOpenAccessCodes = {
                    scope.launch { drawerState.close() }
                    viewModel.openCodeSheet(null)
                },
                onSignOut = {
                    scope.launch { drawerState.close() }
                    viewModel.stopGeneration()
                    viewModel.stopVoiceCall()
                    signOutUser(credentialManager, scope)
                }
            )
        }
    ) {
        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = innerPadding.calculateBottomPadding() * 0f)
            ) {
                Crossfade(
                    targetState = currentScreen,
                    animationSpec = if (animationsEnabled) tween(200) else tween(0),
                    label = "screenTransition"
                ) { screen ->
                    when (screen) {
                        AppScreen.CHAT -> ChatScreen(
                            greetingName = displayName,
                            messagesState = messagesState,
                            streamingText = streamingText,
                            streamingSources = streamingSources,
                            isWaitingFirstToken = isWaitingFirstToken,
                            isGenerating = isGenerating,
                            isGeneratingImage = isGeneratingImage,
                            generatedBitmaps = generatedBitmaps,
                            chatError = chatError,
                            inputText = inputText,
                            selectedModel = activeModel,
                            isModelUnlocked = isModelUnlocked,
                            selectedEffort = selectedEffort,
                            webSearchEnabled = webSearchEnabled,
                            webSearchAvailable = viewModel.isWebSearchAvailable,
                            imageModeEnabled = imageModeEnabled,
                            imageModeAvailable = viewModel.isImageGenerationAvailable,
                            isDictating = isDictating,
                            justUnlockedHalo = justUnlockedModelId == activeModel.id,
                            onHaloShown = viewModel::clearJustUnlockedHalo,
                            onMenuClick = { scope.launch { drawerState.open() } },
                            onInputChange = viewModel::onInputChanged,
                            onToggleWebSearch = viewModel::toggleWebSearch,
                            onToggleImageMode = viewModel::toggleImageMode,
                            onVoiceCallClick = { viewModel.navigateTo(AppScreen.VOICE_CALL) },
                            onDictationClick = {
                                if (isDictating) viewModel.stopDictation() else viewModel.startDictation()
                            },
                            onEffortClick = viewModel::openEffortSheet,
                            onModelClick = viewModel::openModelSheet,
                            onSendClick = { viewModel.sendMessage() },
                            onStopClick = viewModel::stopGeneration,
                            onReadAloud = viewModel::readAloud,
                            onSaveBitmap = { bmp -> viewModel.saveBitmapToGallery(context, bmp) }
                        )

                        AppScreen.VOICE_CALL -> VoiceCallScreen(
                            modelShortName = activeModel.shortName,
                            status = voiceCallStatus,
                            isMuted = voiceMicMuted,
                            partialTranscript = voicePartialText,
                            lastReply = voiceLastReply,
                            errorMessage = voiceError,
                            onStartTurn = viewModel::startVoiceCallTurn,
                            onToggleMute = viewModel::toggleVoiceMute,
                            onHangUp = viewModel::navigateBack
                        )

                        AppScreen.FUNCTIONS -> FunctionsScreen(
                            onSelectFunction = viewModel::applyGuidedFunction,
                            onBack = viewModel::navigateBack
                        )

                        AppScreen.SETTINGS -> SettingsScreen(
                            profile = profile,
                            fallbackName = displayName,
                            models = models,
                            unlockedModelIds = unlockedIds,
                            todayUsage = todayUsage,
                            onSave = viewModel::saveSettings,
                            onBack = viewModel::navigateBack
                        )

                        AppScreen.CONNECTORS -> ConnectorsScreen(
                            connectorsEnabled = connectorsEnabled,
                            onToggleConnector = viewModel::toggleConnector,
                            onBack = viewModel::navigateBack
                        )

                        AppScreen.ADMIN_CODES -> if (viewModel.isAdmin) {
                            AdminCodesScreen(
                                codesState = adminCodesState,
                                onGenerateBatch = viewModel::generateAdminCodes,
                                onBack = viewModel::navigateBack
                            )
                        } else {
                            LaunchedEffect(Unit) { viewModel.navigateBack() }
                        }
                    }
                }
            }
        }
    }

    if (showModelSheet) {
        ModelSelectorSheet(
            models = models,
            selectedModelId = activeModel.id,
            unlockedModelIds = unlockedIds,
            onSelect = viewModel::selectModel,
            onDismiss = viewModel::dismissModelSheet
        )
    }

    if (showEffortSheet) {
        EffortSelectorSheet(
            model = activeModel,
            selectedEffort = selectedEffort,
            onSelect = viewModel::selectEffort,
            onDismiss = viewModel::dismissEffortSheet
        )
    }

    if (showCodeSheet) {
        AccessCodeSheet(
            targetModel = codeSheetTargetModel,
            state = codeSheetState,
            onSubmit = viewModel::submitAccessCode,
            onDismiss = viewModel::dismissCodeSheet
        )
    }
}
