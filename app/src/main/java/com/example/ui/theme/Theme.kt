package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

private val SignalRadarColorScheme = darkColorScheme(
    primary = EmeraldTeal,
    onPrimary = ObsidianBg,
    primaryContainer = EmeraldTealSoft,
    onPrimaryContainer = EmeraldTeal,
    secondary = GoldAccent,
    onSecondary = ObsidianBg,
    secondaryContainer = CardElevated,
    onSecondaryContainer = TextPrimary,
    tertiary = BullishGreen,
    onTertiary = ObsidianBg,
    background = ObsidianBg,
    onBackground = TextPrimary,
    surface = ObsidianSurface,
    onSurface = TextPrimary,
    surfaceVariant = CardDark,
    onSurfaceVariant = TextSecondary,
    outline = BorderSubtle,
    outlineVariant = BorderGlow,
    error = BearishRed,
    onError = TextPrimary,
    errorContainer = BearishContainer,
    onErrorContainer = BearishRed
)

val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun SignalRadarTheme(
    content: @Composable () -> Unit
) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MaterialTheme(
            colorScheme = SignalRadarColorScheme,
            typography = Typography,
            shapes = AppShapes,
            content = content
        )
    }
}
