package com.example.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.example.data.local.ThemeMode

@Immutable
data class AdaptivePalette(
    val darkAccent: Color = DefaultCoral,
    val darkSecondaryAccent: Color = DefaultAmber,
    val darkAmbientTop: Color = Color(0xFF1E1722),
    val lightAccent: Color = DefaultCoralLightTheme,
    val lightSecondaryAccent: Color = DefaultAmberLightTheme,
    val lightAmbientTop: Color = Color(0xFFEFE6E2),
)

@Immutable
data class ResolvedAdaptivePalette(
    val isDark: Boolean = true,
    val accent: Color = DefaultCoral,
    val secondaryAccent: Color = DefaultAmber,
    val ambientTop: Color = Color(0xFF1E1722),
    val ambientBottom: Color = ObsidianBg,
    val mutedText: Color = TextMuted,
    val glassSurface: Color = Color(0x3D000000),
)

val LocalAdaptivePalette = staticCompositionLocalOf { ResolvedAdaptivePalette() }

@Composable
fun LirikPlayTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    adaptivePalette: AdaptivePalette = AdaptivePalette(),
    content: @Composable () -> Unit,
) {
    val systemDark = isSystemInDarkTheme()
    val isDark = when (themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
    }

    val animSpec = tween<Color>(durationMillis = 550, easing = FastOutSlowInEasing)

    val animatedAccent by animateColorAsState(
        targetValue = if (isDark) adaptivePalette.darkAccent else adaptivePalette.lightAccent,
        animationSpec = animSpec,
        label = "accentColor",
    )
    val animatedSecondary by animateColorAsState(
        targetValue = if (isDark) adaptivePalette.darkSecondaryAccent else adaptivePalette.lightSecondaryAccent,
        animationSpec = animSpec,
        label = "secondaryAccentColor",
    )
    val animatedAmbientTop by animateColorAsState(
        targetValue = if (isDark) adaptivePalette.darkAmbientTop else adaptivePalette.lightAmbientTop,
        animationSpec = animSpec,
        label = "ambientTopColor",
    )
    val animatedAmbientBottom by animateColorAsState(
        targetValue = if (isDark) ObsidianBg else AlabasterBg,
        animationSpec = animSpec,
        label = "ambientBottomColor",
    )
    val animatedSurface by animateColorAsState(
        targetValue = if (isDark) ObsidianSurface else AlabasterSurface,
        animationSpec = animSpec,
        label = "surfaceColor",
    )
    val animatedSurfaceElevated by animateColorAsState(
        targetValue = if (isDark) ObsidianSurfaceElevated else AlabasterSurfaceElevated,
        animationSpec = animSpec,
        label = "surfaceElevatedColor",
    )
    val animatedSurfaceHighest by animateColorAsState(
        targetValue = if (isDark) ObsidianSurfaceHighest else AlabasterSurfaceHighest,
        animationSpec = animSpec,
        label = "surfaceHighestColor",
    )
    val animatedTextPrimary by animateColorAsState(
        targetValue = if (isDark) TextPrimary else LightTextPrimary,
        animationSpec = animSpec,
        label = "textPrimaryColor",
    )
    val animatedTextSecondary by animateColorAsState(
        targetValue = if (isDark) TextSecondary else LightTextSecondary,
        animationSpec = animSpec,
        label = "textSecondaryColor",
    )
    val animatedBorder by animateColorAsState(
        targetValue = if (isDark) ObsidianBorder else AlabasterBorder,
        animationSpec = animSpec,
        label = "borderColor",
    )

    val colorScheme = if (isDark) {
        darkColorScheme(
            primary = animatedAccent,
            onPrimary = ObsidianBg,
            primaryContainer = animatedAccent.copy(alpha = 0.22f),
            onPrimaryContainer = animatedTextPrimary,
            secondary = animatedSecondary,
            onSecondary = ObsidianBg,
            secondaryContainer = animatedSurfaceElevated,
            onSecondaryContainer = animatedTextPrimary,
            tertiary = DefaultTeal,
            background = animatedAmbientBottom,
            onBackground = animatedTextPrimary,
            surface = animatedSurface,
            onSurface = animatedTextPrimary,
            surfaceVariant = animatedSurfaceElevated,
            onSurfaceVariant = animatedTextSecondary,
            surfaceContainerLowest = animatedAmbientBottom,
            surfaceContainerLow = animatedSurface,
            surfaceContainer = animatedSurfaceElevated,
            surfaceContainerHigh = animatedSurfaceHighest,
            outline = animatedBorder,
            error = ErrorRed,
            onError = Color.White,
        )
    } else {
        lightColorScheme(
            primary = animatedAccent,
            onPrimary = Color.White,
            primaryContainer = animatedAccent.copy(alpha = 0.14f),
            onPrimaryContainer = animatedTextPrimary,
            secondary = animatedSecondary,
            onSecondary = Color.White,
            secondaryContainer = animatedSurfaceElevated,
            onSecondaryContainer = animatedTextPrimary,
            tertiary = DefaultTeal,
            background = animatedAmbientBottom,
            onBackground = animatedTextPrimary,
            surface = animatedSurface,
            onSurface = animatedTextPrimary,
            surfaceVariant = animatedSurfaceElevated,
            onSurfaceVariant = animatedTextSecondary,
            surfaceContainerLowest = animatedAmbientBottom,
            surfaceContainerLow = animatedSurface,
            surfaceContainer = animatedSurfaceElevated,
            surfaceContainerHigh = animatedSurfaceHighest,
            outline = animatedBorder,
            error = ErrorRed,
            onError = Color.White,
        )
    }

    val resolvedAdaptive = ResolvedAdaptivePalette(
        isDark = isDark,
        accent = animatedAccent,
        secondaryAccent = animatedSecondary,
        ambientTop = animatedAmbientTop,
        ambientBottom = animatedAmbientBottom,
        mutedText = if (isDark) TextMuted else LightTextMuted,
        glassSurface = if (isDark) Color(0x3D000000) else Color(0xA6FFFFFF),
    )

    CompositionLocalProvider(LocalAdaptivePalette provides resolvedAdaptive) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = LirikPlayTypography,
            content = content,
        )
    }
}
