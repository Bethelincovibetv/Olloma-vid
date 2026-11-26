package com.aistudio.vidwizard.abcxyz.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val VidWizardDarkScheme = darkColorScheme(
    primary = Indigo600,
    onPrimary = Color.White,
    primaryContainer = Indigo900,
    onPrimaryContainer = Indigo400,
    secondary = Emerald600,
    onSecondary = Color.White,
    secondaryContainer = Teal600,
    onSecondaryContainer = Color.White,
    tertiary = Amber400,
    onTertiary = Slate950,
    background = Slate900,
    onBackground = Slate100,
    surface = Slate800,
    onSurface = Slate100,
    surfaceVariant = Slate850,
    onSurfaceVariant = Slate300,
    surfaceContainerLowest = Slate950,
    outline = Slate700,
    outlineVariant = Slate600,
    error = Red500,
    onError = Color.White
)

private val VidWizardShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun VidWizardTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = VidWizardDarkScheme,
        typography = VidWizardTypography,
        shapes = VidWizardShapes,
        content = content
    )
}
