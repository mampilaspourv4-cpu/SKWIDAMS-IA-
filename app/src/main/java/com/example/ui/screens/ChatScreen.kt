package com.example.ui.screens

import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.rememberAnimationsEnabled
import com.example.domain.ChatMessage
import com.example.domain.EffortLevel
import com.example.domain.ModelConfig
import com.example.domain.UiState
import com.example.domain.WebSource
import com.example.ui.components.InputComposer
import com.example.ui.components.MarkdownText
import kotlinx.coroutines.delay

@Composable
fun ChatScreen(
    greetingName: String,
    messagesState: UiState<List<ChatMessage>>,
    streamingText: String,
    streamingSources: List<WebSource>,
    isWaitingFirstToken: Boolean,
    isGenerating: Boolean,
    isGeneratingImage: Boolean,
    generatedBitmaps: Map<String, Bitmap>,
    chatError: String?,
    inputText: String,
    selectedModel: ModelConfig,
    isModelUnlocked: Boolean,
    selectedEffort: EffortLevel,
    webSearchEnabled: Boolean,
    webSearchAvailable: Boolean,
    imageModeEnabled: Boolean,
    imageModeAvailable: Boolean,
    isDictating: Boolean,
    justUnlockedHalo: Boolean,
    onHaloShown: () -> Unit,
    onMenuClick: () -> Unit,
    onInputChange: (String) -> Unit,
    onToggleWebSearch: () -> Unit,
    onToggleImageMode: () -> Unit,
    onVoiceCallClick: () -> Unit,
    onDictationClick: () -> Unit,
    onEffortClick: () -> Unit,
    onModelClick: () -> Unit,
    onSendClick: () -> Unit,
    onStopClick: () -> Unit,
    onReadAloud: (String) -> Unit,
    onSaveBitmap: (Bitmap) -> Unit
) {
    val animationsEnabled = rememberAnimationsEnabled()
    val listState = rememberLazyListState()
    val messages = (messagesState as? UiState.Success)?.data.orEmpty()
    val isEmptyChat = messagesState is UiState.Success && messages.isEmpty() && !isGenerating && !isGeneratingImage

    // Halo orange bref (une seule fois) après déblocage d'un modèle
    var haloVisible by remember { mutableStateOf(false) }
    LaunchedEffect(justUnlockedHalo) {
        if (justUnlockedHalo) {
            haloVisible = true
            delay(1400L)
            haloVisible = false
            onHaloShown()
        }
    }

    // Défilement automatique fluide
    LaunchedEffect(messages.size, streamingText.length, isGeneratingImage) {
        val total = messages.size + if (isGenerating || isGeneratingImage) 1 else 0
        if (total > 0) {
            listState.animateScrollToItem(total - 1)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .imePadding()
            .navigationBarsPadding()
    ) {
        // Barre du haut sobre : Menu à gauche + SKWIDAMS IA
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onMenuClick,
                modifier = Modifier.testTag("menu_drawer_button")
            ) {
                Icon(
                    imageVector = Icons.Outlined.Menu,
                    contentDescription = "Ouvrir le menu",
                    tint = MaterialTheme.colorScheme.onBackground
                )
            }
            Spacer(Modifier.width(4.dp))
            Text(
                text = "SKWIDAMS IA",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
            if (haloVisible) {
                Spacer(Modifier.width(10.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
                ) {
                    Text(
                        text = "${selectedModel.shortName} actif",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }

        // Corps central
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            when {
                messagesState is UiState.Loading -> {
                    CircularProgressIndicator(
                        color = MaterialTheme.colorScheme.primary,
                        strokeWidth = 2.dp
                    )
                }

                messagesState is UiState.Error -> {
                    Text(
                        text = messagesState.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(24.dp)
                    )
                }

                isEmptyChat -> {
                    EmptyWelcomeView(
                        greetingName = greetingName,
                        animationsEnabled = animationsEnabled
                    )
                }

                else -> {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 720.dp),
                        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(20.dp)
                    ) {
                        items(messages, key = { it.id }) { message ->
                            if (message.role == "user") {
                                UserMessageBubble(message.text, animationsEnabled)
                            } else {
                                AiMessageView(
                                    text = message.text,
                                    sources = message.decodedSources(),
                                    bitmap = generatedBitmaps[message.id],
                                    showCursor = false,
                                    animationsEnabled = animationsEnabled,
                                    onReadAloud = { onReadAloud(message.text) },
                                    onSaveBitmap = onSaveBitmap
                                )
                            }
                        }

                        if (isGeneratingImage) {
                            item(key = "image_loading") {
                                ImageShimmerPlaceholder()
                            }
                        } else if (isGenerating) {
                            item(key = "streaming_message") {
                                if (isWaitingFirstToken) {
                                    ThinkingDotsIndicator()
                                } else {
                                    AiMessageView(
                                        text = streamingText,
                                        sources = streamingSources,
                                        bitmap = null,
                                        showCursor = true,
                                        animationsEnabled = animationsEnabled,
                                        onReadAloud = { onReadAloud(streamingText) },
                                        onSaveBitmap = onSaveBitmap
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Message d'erreur discret au-dessus du champ de saisie
        AnimatedVisibility(visible = !chatError.isNullOrBlank()) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 4.dp),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.errorContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f))
            ) {
                Text(
                    text = chatError.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                )
            }
        }

        // Champ de saisie ancré en bas (monte avec le clavier)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            InputComposer(
                text = inputText,
                onTextChange = onInputChange,
                selectedModel = selectedModel,
                isModelUnlocked = isModelUnlocked,
                selectedEffort = selectedEffort,
                webSearchEnabled = webSearchEnabled,
                webSearchAvailable = webSearchAvailable,
                imageModeEnabled = imageModeEnabled,
                imageModeAvailable = imageModeAvailable,
                isGenerating = isGenerating,
                isDictating = isDictating,
                onToggleWebSearch = onToggleWebSearch,
                onToggleImageMode = onToggleImageMode,
                onVoiceCallClick = onVoiceCallClick,
                onDictationClick = onDictationClick,
                onEffortClick = onEffortClick,
                onModelClick = onModelClick,
                onSendClick = onSendClick,
                onStopClick = onStopClick,
                modifier = Modifier.widthIn(max = 720.dp)
            )
        }
    }
}

@Composable
private fun EmptyWelcomeView(
    greetingName: String,
    animationsEnabled: Boolean
) {
    var visible by remember { mutableStateOf(!animationsEnabled) }
    LaunchedEffect(Unit) {
        if (animationsEnabled) visible = true
    }
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(280))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_skwidams_logo_tile_1797999476039),
                contentDescription = "Logo SKWIDAMS IA",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(72.dp)
                    .clip(RoundedCornerShape(18.dp))
            )
            Spacer(Modifier.height(22.dp))
            Text(
                text = "Bonjour, $greetingName",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun UserMessageBubble(
    text: String,
    animationsEnabled: Boolean
) {
    var visible by remember { mutableStateOf(!animationsEnabled) }
    LaunchedEffect(Unit) { visible = true }

    AnimatedVisibility(
        visible = visible,
        enter = if (animationsEnabled) fadeIn(tween(200)) + slideInVertically(tween(220)) { it / 5 }
        else fadeIn(tween(0))
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
            Surface(
                modifier = Modifier.widthIn(max = 310.dp),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
            ) {
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AiMessageView(
    text: String,
    sources: List<WebSource>,
    bitmap: Bitmap?,
    showCursor: Boolean,
    animationsEnabled: Boolean,
    onReadAloud: () -> Unit,
    onSaveBitmap: (Bitmap) -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var visible by remember { mutableStateOf(!animationsEnabled) }
    LaunchedEffect(Unit) { visible = true }

    AnimatedVisibility(
        visible = visible,
        enter = if (animationsEnabled) fadeIn(tween(220)) else fadeIn(tween(0))
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Pas de bulle pour les réponses IA
            MarkdownText(
                markdown = text,
                showCursor = showCursor
            )

            if (bitmap != null) {
                Spacer(Modifier.height(12.dp))
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column {
                        Image(
                            bitmap = bitmap.asImageBitmap(),
                            contentDescription = "Image générée",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.End
                        ) {
                            TextButton(
                                onClick = { onSaveBitmap(bitmap) },
                                modifier = Modifier.testTag("save_image_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Download,
                                    contentDescription = "Enregistrer",
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("Enregistrer")
                            }
                        }
                    }
                }
            }

            if (sources.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    sources.forEach { source ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier.clickable {
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(source.url)))
                                }
                            }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Language,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    text = source.title,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.widthIn(max = 170.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (!showCursor && text.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(0.dp)) {
                    IconButton(
                        onClick = onReadAloud,
                        modifier = Modifier.testTag("read_aloud_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.VolumeUp,
                            contentDescription = "Lire à voix haute",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = { clipboard.setText(AnnotatedString(text)) },
                        modifier = Modifier.testTag("copy_message_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ContentCopy,
                            contentDescription = "Copier la réponse",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ThinkingDotsIndicator() {
    val transition = rememberInfiniteTransition(label = "dots")
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(vertical = 8.dp)
    ) {
        repeat(3) { idx ->
            val alpha by transition.animateFloat(
                initialValue = 0.25f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(550, delayMillis = idx * 160, easing = LinearEasing),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "dot$idx"
            )
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .alpha(alpha)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary)
            )
        }
    }
}

@Composable
private fun ImageShimmerPlaceholder() {
    val transition = rememberInfiniteTransition(label = "shimmer")
    val alpha by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.85f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "shimmerAlpha"
    )
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(220.dp)
            .alpha(alpha),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                CircularProgressIndicator(
                    modifier = Modifier.size(26.dp),
                    color = MaterialTheme.colorScheme.primary,
                    strokeWidth = 2.dp
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Création de l'image… (30 à 60 s)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
