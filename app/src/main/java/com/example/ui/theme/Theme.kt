package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.data.model.AppThemeMode

@Immutable
data class GlassPalette(
    val isDark: Boolean,
    val cardFill: Color,
    val cardFillElevated: Color,
    val pillFill: Color,
    val borderSpecular: Color,
    val borderSubtle: Color,
    val scrim: Color,
    val mutedText: Color
)

private val LightGlassPalette = GlassPalette(
    isDark = false,
    cardFill = Color(0xBFFFFFFF),         // 75% frosted white
    cardFillElevated = Color(0xE0FFFFFF), // 88% elevated glass
    pillFill = Color(0xD6FFFFFF),         // 84% floating pill
    borderSpecular = Color(0xCCFFFFFF),   // bright glass rim
    borderSubtle = Color(0x280F172A),     // crisp 16% slate edge
    scrim = Color(0x400F172A),
    mutedText = Color(0xFF64748B)
)

private val DarkGlassPalette = GlassPalette(
    isDark = true,
    cardFill = Color(0xB8182232),         // 72% smoked glass
    cardFillElevated = Color(0xDC1E293B), // 86% elevated dark glass
    pillFill = Color(0xD1172131),         // 82% floating dark pill
    borderSpecular = Color(0x30FFFFFF),   // subtle frosty rim
    borderSubtle = Color(0x2694A3B8),     // soft slate edge
    scrim = Color(0x70020617),
    mutedText = Color(0xFF94A3B8)
)

val LocalGlassPalette = staticCompositionLocalOf { LightGlassPalette }

private val LightColors = lightColorScheme(
    primary = LightPrimary,
    onPrimary = LightOnPrimary,
    primaryContainer = LightPrimaryContainer,
    onPrimaryContainer = LightOnPrimaryContainer,
    secondary = LightSecondary,
    onSecondary = LightOnSecondary,
    secondaryContainer = LightSecondaryContainer,
    onSecondaryContainer = LightOnSecondaryContainer,
    tertiary = LightTertiary,
    background = LightCanvas,
    onBackground = LightTextPrimary,
    surface = LightSurface,
    onSurface = LightTextPrimary,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightTextSecondary,
    outline = LightOutline
)

private val DarkColors = darkColorScheme(
    primary = DarkPrimary,
    onPrimary = DarkOnPrimary,
    primaryContainer = DarkPrimaryContainer,
    onPrimaryContainer = DarkOnPrimaryContainer,
    secondary = DarkSecondary,
    onSecondary = DarkOnSecondary,
    secondaryContainer = DarkSecondaryContainer,
    onSecondaryContainer = DarkOnSecondaryContainer,
    tertiary = DarkTertiary,
    background = DarkCanvas,
    onBackground = DarkTextPrimary,
    surface = DarkSurface,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkTextSecondary,
    outline = DarkOutline
)

val ApuShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun ApuDocDeskTheme(
    themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
        AppThemeMode.LIGHT -> false
        AppThemeMode.DARK -> true
    }
    val colors = if (isDark) DarkColors else LightColors
    val glass = if (isDark) DarkGlassPalette else LightGlassPalette

    CompositionLocalProvider(LocalGlassPalette provides glass) {
        MaterialTheme(
            colorScheme = colors,
            typography = ApuTypography,
            shapes = ApuShapes,
            content = content
        )
    }
}
