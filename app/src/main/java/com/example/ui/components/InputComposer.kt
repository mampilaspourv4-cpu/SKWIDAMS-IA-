package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.HapticsHelper
import com.example.core.rememberAnimationsEnabled
import com.example.domain.EffortLevel
import com.example.domain.ModelConfig
import com.example.ui.theme.SkwidAccentMuted

@Composable
fun InputComposer(
    text: String,
    onTextChange: (String) -> Unit,
    selectedModel: ModelConfig,
    isModelUnlocked: Boolean,
    selectedEffort: EffortLevel,
    webSearchEnabled: Boolean,
    webSearchAvailable: Boolean,
    imageModeEnabled: Boolean,
    imageModeAvailable: Boolean,
    isGenerating: Boolean,
    isDictating: Boolean,
    onToggleWebSearch: () -> Unit,
    onToggleImageMode: () -> Unit,
    onVoiceCallClick: () -> Unit,
    onDictationClick: () -> Unit,
    onEffortClick: () -> Unit,
    onModelClick: () -> Unit,
    onSendClick: () -> Unit,
    onStopClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val animationsEnabled = rememberAnimationsEnabled()
    val canSend = text.isNotBlank()

    val sendBgColor by animateColorAsState(
        targetValue = when {
            isGenerating -> MaterialTheme.colorScheme.primary
            canSend -> MaterialTheme.colorScheme.primary
            else -> SkwidAccentMuted
        },
        animationSpec = if (animationsEnabled) tween(200) else tween(0),
        label = "sendBg"
    )

    val sendInteraction = remember { MutableInteractionSource() }
    val sendPressed by sendInteraction.collectIsPressedAsState()
    val sendScale by animateFloatAsState(
        targetValue = if (sendPressed) 0.90f else 1f,
        animationSpec = if (animationsEnabled) spring(stiffness = Spring.StiffnessMedium) else tween(0),
        label = "sendScale"
    )

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(26.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 6.dp)
        ) {
            // Zone de saisie texte au-dessus + micro dictée discret à droite
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 38.dp, max = 140.dp)
                        .padding(vertical = 4.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (text.isEmpty()) {
                        Text(
                            text = when {
                                imageModeEnabled -> "Décrivez l'image à créer…"
                                webSearchEnabled -> "Posez une question web…"
                                else -> "Comment puis-je vous aider ?"
                            },
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    BasicTextField(
                        value = text,
                        onValueChange = onTextChange,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(
                            color = MaterialTheme.colorScheme.onBackground
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        maxLines = 5,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("chat_input_field")
                    )
                }

                IconButton(
                    onClick = {
                        HapticsHelper.tick(context)
                        onDictationClick()
                    },
                    modifier = Modifier.testTag("dictation_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Mic,
                        contentDescription = if (isDictating) "Arrêter la dictée" else "Dicter un message",
                        tint = if (isDictating) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            // UNE SEULE LIGNE d'outils (tient sur téléphone étroit sans défilement horizontal)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Start,
                    modifier = Modifier.weight(1f)
                ) {
                    if (webSearchAvailable) {
                        ToolIconToggle(
                            icon = Icons.Outlined.Language,
                            contentDescription = if (webSearchEnabled) "Désactiver la recherche web" else "Activer la recherche web",
                            active = webSearchEnabled,
                            testTag = "web_search_toggle",
                            onClick = {
                                HapticsHelper.tick(context)
                                onToggleWebSearch()
                            }
                        )
                    }
                    if (imageModeAvailable) {
                        ToolIconToggle(
                            icon = Icons.Outlined.Image,
                            contentDescription = if (imageModeEnabled) "Désactiver le mode image" else "Activer la génération d'image",
                            active = imageModeEnabled,
                            testTag = "image_mode_toggle",
                            onClick = {
                                HapticsHelper.tick(context)
                                onToggleImageMode()
                            }
                        )
                    }
                    ToolIconToggle(
                        icon = Icons.Outlined.Phone,
                        contentDescription = "Lancer un appel vocal",
                        active = false,
                        testTag = "voice_call_button",
                        onClick = {
                            HapticsHelper.tick(context)
                            onVoiceCallClick()
                        }
                    )

                    // Sélecteur d'effort compact (icône + libellé court)
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(onClick = {
                                HapticsHelper.tick(context)
                                onEffortClick()
                            })
                            .padding(horizontal = 6.dp, vertical = 8.dp)
                            .testTag("effort_selector_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Outlined.Tune,
                                contentDescription = "Niveau d'effort",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(3.dp))
                            Text(
                                text = selectedEffort.shortFr,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    // Sélecteur de modèle compact (nom court + cadenas si verrouillé)
                    Box(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(onClick = {
                                HapticsHelper.tick(context)
                                onModelClick()
                            })
                            .padding(horizontal = 6.dp, vertical = 8.dp)
                            .testTag("model_selector_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (!isModelUnlocked) {
                                Icon(
                                    imageVector = Icons.Outlined.Lock,
                                    contentDescription = "Modèle verrouillé",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(Modifier.width(3.dp))
                            }
                            Text(
                                text = selectedModel.shortName,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Spacer(Modifier.width(4.dp))

                // Bouton d'envoi rond (#654838 inactif -> #D0643E prêt / Arrêter)
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(40.dp)
                        .scale(sendScale)
                        .clip(CircleShape)
                        .background(sendBgColor)
                        .semantics {
                            contentDescription = if (isGenerating) "Arrêter la génération" else "Envoyer le message"
                        }
                        .clickable(
                            interactionSource = sendInteraction,
                            indication = null,
                            enabled = isGenerating || canSend,
                            onClick = {
                                HapticsHelper.tick(context)
                                if (isGenerating) onStopClick() else onSendClick()
                            }
                        )
                        .testTag(if (isGenerating) "stop_button" else "send_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isGenerating) Icons.Rounded.Stop else Icons.Rounded.ArrowUpward,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ToolIconToggle(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    active: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    val bgColor = if (active) MaterialTheme.colorScheme.primaryContainer else androidx.compose.ui.graphics.Color.Transparent
    val tint = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant

    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .size(36.dp)
            .clip(CircleShape)
            .background(bgColor)
            .clickable(onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(19.dp)
        )
    }
}
