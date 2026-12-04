package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val GoldObsidianColorScheme = darkColorScheme(
    primary = GoldPrimary,
    onPrimary = GoldOnPrimary,
    primaryContainer = GoldContainer,
    onPrimaryContainer = GoldBright,
    secondary = BullishEmerald,
    onSecondary = ObsidianBlack,
    secondaryContainer = BullishContainer,
    onSecondaryContainer = BullishEmerald,
    tertiary = InfoCyan,
    onTertiary = ObsidianBlack,
    background = ObsidianBlack,
    onBackground = TextPrimary,
    surface = ObsidianSurface,
    onSurface = TextPrimary,
    surfaceVariant = ObsidianCard,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = ObsidianBlack,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = ObsidianCard,
    surfaceContainerHigh = ObsidianElevated,
    outline = ObsidianBorder,
    outlineVariant = ObsidianBorder,
    error = BearishCrimson,
    onError = TextPrimary,
    errorContainer = BearishContainer,
    onErrorContainer = BearishCrimson
)

private val HighContrastGoldColorScheme = GoldObsidianColorScheme.copy(
    background = androidx.compose.ui.graphics.Color.Black,
    surface = ObsidianBlack,
    surfaceVariant = ObsidianSurface,
    primary = GoldBright
)

val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp)
)

@Composable
fun AiScalpingBotTheme(
    highContrastDark: Boolean = false,
    content: @Composable () -> Unit
) {
    val scheme = if (highContrastDark) HighContrastGoldColorScheme else GoldObsidianColorScheme
    MaterialTheme(
        colorScheme = scheme,
        typography = AppTypography,
        shapes = AppShapes,
        content = content
    )
}
