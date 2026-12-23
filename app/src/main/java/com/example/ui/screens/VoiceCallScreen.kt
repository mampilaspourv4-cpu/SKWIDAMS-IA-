package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CallEnd
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.MicOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.core.rememberAnimationsEnabled
import com.example.ui.viewmodel.VoiceCallStatus

@Composable
fun VoiceCallScreen(
    modelShortName: String,
    status: VoiceCallStatus,
    isMuted: Boolean,
    partialTranscript: String,
    lastReply: String,
    errorMessage: String?,
    onStartTurn: () -> Unit,
    onToggleMute: () -> Unit,
    onHangUp: () -> Unit
) {
    BackHandler { onHangUp() }

    val context = LocalContext.current
    val animationsEnabled = rememberAnimationsEnabled()
    var hasMicPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasMicPermission = granted
        if (granted) onStartTurn()
    }

    LaunchedEffect(Unit) {
        if (!hasMicPermission) {
            permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        } else {
            onStartTurn()
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "callOrb")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            tween(if (status == VoiceCallStatus.SPEAKING) 420 else 950),
            RepeatMode.Reverse
        ),
        label = "pulse"
    )
    val rotationAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            tween(2800, easing = LinearEasing),
            RepeatMode.Restart
        ),
        label = "rot"
    )

    val accentColor = MaterialTheme.colorScheme.primary
    val borderColor = MaterialTheme.colorScheme.outline
    val surfaceColor = MaterialTheme.colorScheme.surfaceVariant

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 28.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "SKWIDAMS IA",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = modelShortName,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Grand rond central sobre selon l'état
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier
                    .size(210.dp)
                    .clickable(enabled = hasMicPermission && !isMuted && status == VoiceCallStatus.IDLE) {
                        onStartTurn()
                    }
                    .testTag("voice_orb_button"),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val baseRadius = size.minDimension * 0.34f
                    val activeRadius = when {
                        !animationsEnabled -> baseRadius
                        status == VoiceCallStatus.LISTENING || status == VoiceCallStatus.SPEAKING ->
                            baseRadius * pulseScale
                        else -> baseRadius
                    }
                    drawCircle(
                        color = surfaceColor,
                        radius = baseRadius
                    )
                    if (status == VoiceCallStatus.LISTENING) {
                        drawCircle(
                            color = accentColor.copy(alpha = 0.25f),
                            radius = activeRadius * 1.18f,
                            style = Stroke(width = 3.dp.toPx())
                        )
                    }
                    if (status == VoiceCallStatus.THINKING && animationsEnabled) {
                        drawArc(
                            color = accentColor,
                            startAngle = rotationAngle,
                            sweepAngle = 110f,
                            useCenter = false,
                            style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
                        )
                    } else {
                        drawCircle(
                            color = if (status == VoiceCallStatus.SPEAKING || status == VoiceCallStatus.LISTENING) accentColor else borderColor,
                            radius = activeRadius,
                            style = Stroke(width = 2.5.dp.toPx())
                        )
                    }
                }

                Text(
                    text = status.labelFr,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            Spacer(Modifier.height(24.dp))

            val caption = when {
                !hasMicPermission -> "Autorisez le micro pour lancer l'appel vocal."
                !errorMessage.isNullOrBlank() -> errorMessage
                partialTranscript.isNotBlank() -> partialTranscript
                lastReply.isNotBlank() -> lastReply
                status == VoiceCallStatus.IDLE -> "Touchez le cercle pour parler."
                else -> ""
            }
            if (caption.isNotBlank()) {
                Text(
                    text = caption,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (!errorMessage.isNullOrBlank() || !hasMicPermission) MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 12.dp)
                )
            }
        }

        // Boutons Couper le micro et Raccrocher
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Surface(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onToggleMute)
                        .testTag("voice_mute_button"),
                    shape = CircleShape,
                    color = if (isMuted) MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isMuted) Icons.Outlined.MicOff else Icons.Outlined.Mic,
                            contentDescription = if (isMuted) "Réactiver le micro" else "Couper le micro",
                            tint = if (isMuted) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = if (isMuted) "Micro coupé" else "Couper le micro",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Surface(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onHangUp)
                        .testTag("voice_hangup_button"),
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.error
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.CallEnd,
                            contentDescription = "Raccrocher",
                            tint = MaterialTheme.colorScheme.onError,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Raccrocher",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
