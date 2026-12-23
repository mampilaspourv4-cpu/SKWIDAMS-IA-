package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.rememberAnimationsEnabled
import com.example.domain.EffortLevel
import com.example.domain.ModelConfig
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ModelSelectorSheet(
    models: List<ModelConfig>,
    selectedModelId: String,
    unlockedModelIds: Set<String>,
    onSelect: (ModelConfig) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val animationsEnabled = rememberAnimationsEnabled()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Choisir un modèle",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(Modifier.height(2.dp))

            models.forEachIndexed { index, model ->
                var visible by remember { mutableStateOf(!animationsEnabled) }
                LaunchedEffect(Unit) {
                    if (animationsEnabled) {
                        delay(index * 40L)
                        visible = true
                    }
                }
                val unlocked = model.free || unlockedModelIds.contains(model.id)
                val selected = model.id == selectedModelId

                AnimatedVisibility(
                    visible = visible,
                    enter = fadeIn(tween(180)) + slideInVertically(
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                        initialOffsetY = { it / 4 }
                    )
                ) {
                    ModelOptionCard(
                        model = model,
                        unlocked = unlocked,
                        selected = selected,
                        animationsEnabled = animationsEnabled,
                        onClick = { onSelect(model) }
                    )
                }
            }
        }
    }
}

@Composable
private fun ModelOptionCard(
    model: ModelConfig,
    unlocked: Boolean,
    selected: Boolean,
    animationsEnabled: Boolean,
    onClick: () -> Unit
) {
    var tappedLocked by remember { mutableStateOf(false) }
    val liftY by animateDpAsState(
        targetValue = if (tappedLocked) (-4).dp else 0.dp,
        animationSpec = if (animationsEnabled) spring(stiffness = Spring.StiffnessMedium) else tween(0),
        label = "lockedLift"
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
        animationSpec = if (animationsEnabled) tween(200) else tween(0),
        label = "modelBorder"
    )

    LaunchedEffect(tappedLocked) {
        if (tappedLocked) {
            delay(130L)
            tappedLocked = false
            onClick()
        }
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .offset(y = liftY)
            .clickable {
                if (!unlocked && animationsEnabled) {
                    tappedLocked = true
                } else {
                    onClick()
                }
            }
            .testTag("model_card_${model.id}"),
        shape = RoundedCornerShape(18.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
        else MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(if (selected) 1.5.dp else 1.dp, borderColor)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = model.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    if (model.free) {
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Gratuit",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = model.specialty,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.width(12.dp))
            when {
                !unlocked -> Icon(
                    imageVector = Icons.Outlined.Lock,
                    contentDescription = "Verrouillé",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                selected -> Icon(
                    imageVector = Icons.Outlined.Check,
                    contentDescription = "Sélectionné",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EffortSelectorSheet(
    model: ModelConfig,
    selectedEffort: EffortLevel,
    onSelect: (EffortLevel) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val allowed = model.allowedEfforts()
    val animationsEnabled = rememberAnimationsEnabled()

    val targetFraction = (selectedEffort.rank - 1) / 4f
    val gaugeFraction by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = if (animationsEnabled) spring(stiffness = Spring.StiffnessLow) else tween(0),
        label = "gaugeNeedle"
    )

    val trackColor = MaterialTheme.colorScheme.outline
    val accentColor = MaterialTheme.colorScheme.primary
    val needleTipColor = MaterialTheme.colorScheme.onBackground

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "Niveau d'effort",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(12.dp))

            // Jauge avec aiguille animée
            Canvas(
                modifier = Modifier
                    .size(width = 180.dp, height = 98.dp)
            ) {
                val strokeWidth = 10.dp.toPx()
                val arcSize = Size(size.width - strokeWidth, (size.height - strokeWidth) * 1.85f)
                val topLeft = Offset(strokeWidth / 2f, strokeWidth / 2f)
                drawArc(
                    color = trackColor,
                    startAngle = 180f,
                    sweepAngle = 180f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )
                drawArc(
                    color = accentColor,
                    startAngle = 180f,
                    sweepAngle = 180f * gaugeFraction.coerceIn(0.05f, 1f),
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )
                val center = Offset(size.width / 2f, size.height - 6.dp.toPx())
                val radius = size.width * 0.34f
                val angleRad = PI * (1.0 - gaugeFraction)
                val tip = Offset(
                    center.x + (radius * cos(angleRad)).toFloat(),
                    center.y - (radius * sin(angleRad)).toFloat()
                )
                drawLine(
                    color = needleTipColor,
                    start = center,
                    end = tip,
                    strokeWidth = 3.dp.toPx(),
                    cap = StrokeCap.Round
                )
                drawCircle(color = accentColor, radius = 6.dp.toPx(), center = center)
            }

            Spacer(Modifier.height(12.dp))

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                EffortLevel.entries.forEach { level ->
                    val isAllowed = allowed.contains(level)
                    val isSelected = level == selectedEffort
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = isAllowed) { onSelect(level) }
                            .testTag("effort_option_${level.id}"),
                        shape = RoundedCornerShape(16.dp),
                        color = when {
                            isSelected -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                            isAllowed -> MaterialTheme.colorScheme.surfaceContainerHigh
                            else -> MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.5f)
                        },
                        border = BorderStroke(
                            width = if (isSelected) 1.5.dp else 1.dp,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = if (isAllowed) 1f else 0.4f)
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(
                                    text = level.labelFr,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (isAllowed) MaterialTheme.colorScheme.onBackground
                                    else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                                )
                                Text(
                                    text = when (level) {
                                        EffortLevel.LOW -> "Rapide et bref"
                                        EffortLevel.MEDIUM -> "Équilibré"
                                        EffortLevel.HIGH -> "Raisonne davantage et vérifie"
                                        EffortLevel.MAX -> "Analyse approfondie (Abyss)"
                                        EffortLevel.ULTRA -> "Auto-vérification complète (Abyss)"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (isAllowed) 1f else 0.4f)
                                )
                            }
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Outlined.Check,
                                    contentDescription = "Effort sélectionné",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            } else if (!isAllowed) {
                                Icon(
                                    imageVector = Icons.Outlined.Lock,
                                    contentDescription = "Non disponible sur ce modèle",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
