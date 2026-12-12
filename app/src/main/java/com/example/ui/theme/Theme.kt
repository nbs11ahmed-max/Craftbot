package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val CraftBotColorScheme = darkColorScheme(
    primary = DiamondCyan,
    onPrimary = OnDiamondCyan,
    primaryContainer = DiamondCyanContainer,
    onPrimaryContainer = DiamondCyan,
    secondary = EmeraldGreen,
    onSecondary = OnEmeraldGreen,
    secondaryContainer = EmeraldGreenContainer,
    onSecondaryContainer = EmeraldGreen,
    tertiary = GoldAmber,
    onTertiary = ObsidianBg,
    tertiaryContainer = GoldAmberContainer,
    onTertiaryContainer = GoldAmber,
    background = ObsidianBg,
    onBackground = TextPrimary,
    surface = ObsidianSurface,
    onSurface = TextPrimary,
    surfaceVariant = ObsidianSurfaceElevated,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = ObsidianBg,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = ObsidianSurfaceElevated,
    surfaceContainerHigh = ObsidianSurfaceHigh,
    surfaceContainerHighest = ObsidianSurfaceHigh,
    outline = ObsidianOutline,
    outlineVariant = ObsidianOutline.copy(alpha = 0.55f),
    error = RedstoneRed,
    onError = TextPrimary,
    errorContainer = RedstoneRedContainer,
    onErrorContainer = RedstoneRed,
)

@Composable
fun CraftBotTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = CraftBotColorScheme,
        typography = Typography,
        content = content,
    )
}

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = true,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    CraftBotTheme(content = content)
}
