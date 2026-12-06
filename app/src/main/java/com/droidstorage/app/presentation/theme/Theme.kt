package com.droidstorage.app.presentation.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DroidDarkColorScheme = darkColorScheme(
    primary = DroidColors.CyanPrimary,
    onPrimary = Color(0xFF001F26),
    primaryContainer = DroidColors.CyanContainer,
    onPrimaryContainer = DroidColors.CyanSoft,

    secondary = DroidColors.ElectricBlue,
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = DroidColors.ElectricBlueContainer,
    onSecondaryContainer = DroidColors.ElectricBlueSoft,

    tertiary = DroidColors.NeonMint,
    onTertiary = Color(0xFF002117),

    background = DroidColors.ObsidianBg,
    onBackground = DroidColors.TextPrimary,

    surface = DroidColors.SurfaceBase,
    onSurface = DroidColors.TextPrimary,
    surfaceVariant = DroidColors.SurfaceElevated,
    onSurfaceVariant = DroidColors.TextSecondary,

    surfaceContainerLowest = DroidColors.ObsidianBg,
    surfaceContainerLow = DroidColors.SurfaceBase,
    surfaceContainer = DroidColors.SurfaceCard,
    surfaceContainerHigh = DroidColors.SurfaceElevated,
    surfaceContainerHighest = DroidColors.SurfaceBright,

    outline = DroidColors.BorderSubtle,
    outlineVariant = Color(0xFF1A2538),

    error = DroidColors.CoralDanger,
    onError = Color(0xFF2B0004),
    errorContainer = DroidColors.DangerContainer,
    onErrorContainer = Color(0xFFFFB4AB)
)

@Composable
fun DroidStorageTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = DroidDarkColorScheme,
        typography = DroidTypography,
        shapes = DroidShapes,
        content = content
    )
}
