package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.core.HapticsHelper
import com.example.core.rememberAnimationsEnabled
import com.example.domain.ModelConfig
import com.example.ui.viewmodel.CodeSheetState
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Mise en forme automatique SKWID-XXXXXXXX-MODELE pendant la saisie.
 */
private fun formatSkwidCode(raw: String): String {
    val clean = raw.uppercase(Locale.US).filter { it.isLetterOrDigit() }
    val withoutPrefix = if (clean.startsWith("SKWID")) clean.removePrefix("SKWID") else clean
    val trimmed = withoutPrefix.take(13) // 8 random + up to 5 tag (ABYSS)
    return buildString {
        if (clean.isEmpty()) return@buildString
        append("SKWID-")
        val middle = trimmed.take(8)
        append(middle)
        if (trimmed.length > 8) {
            append("-")
            append(trimmed.drop(8))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccessCodeSheet(
    targetModel: ModelConfig?,
    state: CodeSheetState,
    onSubmit: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val animationsEnabled = rememberAnimationsEnabled()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val focusRequester = remember { FocusRequester() }

    var input by remember {
        mutableStateOf("")
    }

    // Secousse horizontale en cas d'erreur
    val shakeX = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        delay(150L)
        runCatching { focusRequester.requestFocus() }
    }

    LaunchedEffect(state) {
        when (state) {
            is CodeSheetState.Error -> {
                HapticsHelper.error(context)
                if (animationsEnabled) {
                    val deltas = listOf(-14f, 14f, -10f, 10f, -6f, 6f, 0f)
                    deltas.forEach { target ->
                        shakeX.animateTo(target, animationSpec = tween(42))
                    }
                }
            }
            is CodeSheetState.Success -> {
                HapticsHelper.success(context)
                delay(900L)
                onDismiss()
            }
            else -> Unit
        }
    }

    val borderColor by animateColorAsState(
        targetValue = when (state) {
            is CodeSheetState.Error -> MaterialTheme.colorScheme.error
            is CodeSheetState.Success -> MaterialTheme.colorScheme.tertiary
            else -> MaterialTheme.colorScheme.primary
        },
        animationSpec = if (animationsEnabled) tween(200) else tween(0),
        label = "codeBorder"
    )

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
                .padding(horizontal = 24.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = when (state) {
                        is CodeSheetState.Success -> Icons.Outlined.LockOpen
                        else -> Icons.Outlined.Lock
                    },
                    contentDescription = null,
                    tint = if (state is CodeSheetState.Success) MaterialTheme.colorScheme.tertiary
                    else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = if (targetModel != null) "Débloquer ${targetModel.name}"
                    else "Entrez votre code d'accès",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            if (state is CodeSheetState.Success) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = "Débloqué",
                        tint = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.size(32.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "${state.modelName} est débloqué !",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                }
            } else {
                Text(
                    text = "Format : SKWID-XXXXXXXX-MODELE",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = input,
                    onValueChange = { raw ->
                        input = formatSkwidCode(raw)
                    },
                    placeholder = {
                        Text(
                            "SKWID-7K4M92QP-ABYSS",
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                        )
                    },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(fontFamily = FontFamily.Monospace),
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Characters,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            if (input.isNotBlank() && state !is CodeSheetState.Checking) {
                                onSubmit(input)
                            }
                        }
                    ),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = borderColor,
                        unfocusedBorderColor = if (state is CodeSheetState.Error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outline,
                        cursorColor = MaterialTheme.colorScheme.primary
                    ),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .offset { IntOffset(shakeX.value.roundToInt(), 0) }
                        .focusRequester(focusRequester)
                        .testTag("access_code_input")
                )

                AnimatedVisibility(
                    visible = state is CodeSheetState.Error,
                    enter = fadeIn(tween(180))
                ) {
                    val msg = (state as? CodeSheetState.Error)?.messageFr.orEmpty()
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                Spacer(Modifier.height(2.dp))

                Button(
                    onClick = { onSubmit(input) },
                    enabled = input.length >= 15 && state !is CodeSheetState.Checking,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    border = BorderStroke(0.dp, androidx.compose.ui.graphics.Color.Transparent),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("unlock_code_button")
                ) {
                    if (state is CodeSheetState.Checking) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Text("Débloquer", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}
