package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = EmeraldPrimary,
    onPrimary = PureWhite,
    primaryContainer = EmeraldSoft,
    onPrimaryContainer = EmeraldDark,
    secondary = ObsidianInk,
    onSecondary = PureWhite,
    secondaryContainer = SlateSubtle,
    onSecondaryContainer = ObsidianInk,
    tertiary = EmeraldVibrant,
    onTertiary = ObsidianInk,
    tertiaryContainer = AmberContainer,
    onTertiaryContainer = AmberWarning,
    background = AlabasterBg,
    onBackground = ObsidianInk,
    surface = PureWhite,
    onSurface = ObsidianInk,
    surfaceVariant = SlateSubtle,
    onSurfaceVariant = GraphiteMuted,
    outline = SlateOutline,
    outlineVariant = Color(0xFFE3EAE6),
    error = CoralError,
    onError = PureWhite,
    errorContainer = CoralContainer,
    onErrorContainer = CoralError
)

private val DarkColorScheme = darkColorScheme(
    primary = DarkEmeraldPrimary,
    onPrimary = Color(0xFF04261B),
    primaryContainer = DarkEmeraldContainer,
    onPrimaryContainer = DarkEmeraldPrimary,
    secondary = DarkInk,
    onSecondary = ObsidianInk,
    secondaryContainer = DarkSurfaceHigh,
    onSecondaryContainer = DarkInk,
    tertiary = EmeraldGlow,
    onTertiary = ObsidianInk,
    tertiaryContainer = Color(0xFF3E2B07),
    onTertiaryContainer = Color(0xFFFCD34D),
    background = DarkBg,
    onBackground = DarkInk,
    surface = DarkSurface,
    onSurface = DarkInk,
    surfaceVariant = DarkSurfaceHigh,
    onSurfaceVariant = DarkMuted,
    outline = DarkOutline,
    outlineVariant = Color(0xFF1F3129),
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A),
    errorContainer = Color(0xFF450A0A),
    onErrorContainer = Color(0xFFFECACA)
)

val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = AppShapes,
        content = content
    )
}
