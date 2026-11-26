package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp

private val VisionAiDarkColorScheme = darkColorScheme(
    primary = ElectricCyan,
    onPrimary = PureBlack,
    primaryContainer = CyanTint,
    onPrimaryContainer = TextPrimary,
    secondary = SafeTeal,
    onSecondary = PureBlack,
    secondaryContainer = SlateSurfaceElevated,
    onSecondaryContainer = TextPrimary,
    tertiary = CautionAmber,
    onTertiary = PureBlack,
    background = SlateBackground,
    onBackground = TextPrimary,
    surface = SlateSurface,
    onSurface = TextPrimary,
    surfaceVariant = SlateSurfaceElevated,
    onSurfaceVariant = TextSecondary,
    outline = SlateOutline,
    error = DangerCoral,
    onError = TextPrimary
)

private val VisionAiShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun VisionAiTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = VisionAiDarkColorScheme,
        typography = VisionAiTypography,
        shapes = VisionAiShapes,
        content = content
    )
}
