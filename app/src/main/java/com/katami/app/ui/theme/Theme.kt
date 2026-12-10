package com.katami.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val KatamiColors = darkColorScheme(
    primary = KatamiAccent,
    onPrimary = KatamiBackground,
    primaryContainer = KatamiWindow,
    onPrimaryContainer = KatamiText,
    secondary = KatamiMuted,
    background = KatamiBackground,
    onBackground = KatamiText,
    surface = KatamiSurface,
    onSurface = KatamiText,
    surfaceVariant = KatamiWindow,
    onSurfaceVariant = KatamiMuted,
    surfaceContainer = KatamiSurface,
    outline = KatamiLine,
    outlineVariant = KatamiLine,
    error = KatamiError,
    errorContainer = KatamiErrorSurface,
    onErrorContainer = KatamiText
)

private val terminalCorners = RoundedCornerShape(0.dp)
private val KatamiShapes = Shapes(
    extraSmall = terminalCorners,
    small = terminalCorners,
    medium = terminalCorners,
    large = terminalCorners,
    extraLarge = terminalCorners
)

@Composable
fun KatamiTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = KatamiColors,
        typography = KatamiTypography,
        shapes = KatamiShapes,
        content = content
    )
}
