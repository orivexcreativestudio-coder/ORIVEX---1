package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ColorTokenHighest = androidx.compose.ui.graphics.Color(0xFF2B3548)

private val StudioColorScheme = darkColorScheme(
    primary = CinemaCyan,
    onPrimary = OnCinemaCyan,
    primaryContainer = CinemaCyanContainer,
    onPrimaryContainer = CinemaCyan,
    secondary = CinemaAmber,
    onSecondary = OnCinemaAmber,
    secondaryContainer = CinemaAmberContainer,
    onSecondaryContainer = CinemaAmber,
    tertiary = AiViolet,
    onTertiary = StudioObsidian,
    tertiaryContainer = AiVioletContainer,
    onTertiaryContainer = AiViolet,
    background = StudioObsidian,
    onBackground = InkPrimary,
    surface = StudioSurface,
    onSurface = InkPrimary,
    surfaceVariant = StudioSurfaceHigh,
    onSurfaceVariant = InkSecondary,
    surfaceContainerLowest = StudioObsidian,
    surfaceContainerLow = StudioSurface,
    surfaceContainer = StudioSurfaceHigh,
    surfaceContainerHigh = StudioSurfaceHighest,
    surfaceContainerHighest = ColorTokenHighest,
    outline = StudioOutline,
    outlineVariant = StudioOutlineSubtle,
    error = StudioRose,
    onError = StudioObsidian,
    errorContainer = StudioRoseContainer,
    onErrorContainer = StudioRose
)

val ReelCraftShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun ReelCraftTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = StudioColorScheme,
        typography = ReelCraftTypography,
        shapes = ReelCraftShapes,
        content = content
    )
}
