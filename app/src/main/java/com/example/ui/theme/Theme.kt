package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val SkwidDarkColorScheme = darkColorScheme(
    primary = SkwidAccent,
    onPrimary = SkwidCream,
    primaryContainer = SkwidAccentContainer,
    onPrimaryContainer = SkwidCream,
    secondary = SkwidAccentMuted,
    onSecondary = SkwidCream,
    secondaryContainer = SkwidSurfaceElevated,
    onSecondaryContainer = SkwidCream,
    tertiary = SkwidSuccess,
    onTertiary = SkwidBackgroundDeep,
    background = SkwidBackground,
    onBackground = SkwidCream,
    surface = SkwidBackground,
    onSurface = SkwidCream,
    surfaceVariant = SkwidSurface,
    onSurfaceVariant = SkwidSecondaryText,
    surfaceContainerLowest = SkwidBackgroundDeep,
    surfaceContainerLow = SkwidBackground,
    surfaceContainer = SkwidSurface,
    surfaceContainerHigh = SkwidSurfaceElevated,
    surfaceContainerHighest = SkwidUserBubble,
    outline = SkwidBorder,
    outlineVariant = SkwidBorder,
    error = SkwidErrorSoft,
    onError = SkwidBackgroundDeep,
    errorContainer = SkwidErrorContainer,
    onErrorContainer = SkwidCream
)

val SkwidShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun SkwidamsTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = SkwidDarkColorScheme,
        typography = SkwidTypography,
        shapes = SkwidShapes,
        content = content
    )
}
