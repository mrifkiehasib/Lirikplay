package com.example.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class AdaptivePalette(
    val accent: Color = DefaultCoral,
    val secondaryAccent: Color = DefaultAmber,
    val ambientTop: Color = Color(0xFF1E1722),
    val ambientBottom: Color = ObsidianBg,
)

val LocalAdaptivePalette = staticCompositionLocalOf { AdaptivePalette() }

@Composable
fun LirikPlayTheme(
    adaptivePalette: AdaptivePalette = AdaptivePalette(),
    content: @Composable () -> Unit,
) {
    val animatedAccent by animateColorAsState(
        targetValue = adaptivePalette.accent,
        animationSpec = tween(durationMillis = 650),
        label = "accentColor",
    )
    val animatedSecondary by animateColorAsState(
        targetValue = adaptivePalette.secondaryAccent,
        animationSpec = tween(durationMillis = 650),
        label = "secondaryAccentColor",
    )
    val animatedAmbientTop by animateColorAsState(
        targetValue = adaptivePalette.ambientTop,
        animationSpec = tween(durationMillis = 750),
        label = "ambientTopColor",
    )
    val animatedAmbientBottom by animateColorAsState(
        targetValue = adaptivePalette.ambientBottom,
        animationSpec = tween(durationMillis = 750),
        label = "ambientBottomColor",
    )

    val colorScheme = darkColorScheme(
        primary = animatedAccent,
        onPrimary = ObsidianBg,
        primaryContainer = animatedAccent.copy(alpha = 0.22f),
        onPrimaryContainer = TextPrimary,
        secondary = animatedSecondary,
        onSecondary = ObsidianBg,
        secondaryContainer = ObsidianSurfaceElevated,
        onSecondaryContainer = TextPrimary,
        tertiary = DefaultTeal,
        background = ObsidianBg,
        onBackground = TextPrimary,
        surface = ObsidianSurface,
        onSurface = TextPrimary,
        surfaceVariant = ObsidianSurfaceElevated,
        onSurfaceVariant = TextSecondary,
        surfaceContainerLowest = ObsidianBg,
        surfaceContainerLow = ObsidianSurface,
        surfaceContainer = ObsidianSurfaceElevated,
        surfaceContainerHigh = ObsidianSurfaceHighest,
        outline = ObsidianBorder,
        error = ErrorRed,
        onError = ObsidianBg,
    )

    val currentAdaptive = AdaptivePalette(
        accent = animatedAccent,
        secondaryAccent = animatedSecondary,
        ambientTop = animatedAmbientTop,
        ambientBottom = animatedAmbientBottom,
    )

    CompositionLocalProvider(LocalAdaptivePalette provides currentAdaptive) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = LirikPlayTypography,
            content = content,
        )
    }
}
