package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

enum class ThemeMode(val label: String) {
    DARK("Dark"),
    LIGHT("Light"),
    SYSTEM("System"),
}

@Immutable
data class SmartAiExtendedColors(
    val isDark: Boolean,
    val backgroundDeep: Color,
    val glassSurface: Color,
    val glassSurfaceStrong: Color,
    val glassBorder: Color,
    val glassBorderSubtle: Color,
    val glowCyan: Color,
    val glowPurple: Color,
    val glowBlue: Color,
    val success: Color,
    val warning: Color,
    val textTertiary: Color,
    val codeBackground: Color,
    val userBubble: Color,
    val aiBubble: Color,
    val navBarBackground: Color,
) {
    val primaryGradient: Brush
        get() = Brush.linearGradient(listOf(glowBlue, glowPurple))

    val orbGradient: Brush
        get() = Brush.linearGradient(listOf(glowCyan, glowBlue, glowPurple))

    val accentGradient: Brush
        get() = Brush.horizontalGradient(listOf(glowCyan, glowPurple))
}

val DarkExtendedColors = SmartAiExtendedColors(
    isDark = true,
    backgroundDeep = NavyDeep,
    glassSurface = Color(0xB8111B35),
    glassSurfaceStrong = Color(0xDE162242),
    glassBorder = NavyBorder,
    glassBorderSubtle = NavyBorderSubtle,
    glowCyan = NeonCyan,
    glowPurple = NeonPurple,
    glowBlue = NeonBlue,
    success = NeonEmerald,
    warning = NeonAmber,
    textTertiary = TextTertiaryDark,
    codeBackground = Color(0xFF070E20),
    userBubble = Color(0xFF1D4ED8),
    aiBubble = Color(0xCC131E3A),
    navBarBackground = Color(0xEB0A1124),
)

val LightExtendedColors = SmartAiExtendedColors(
    isDark = false,
    backgroundDeep = GlacierBackground,
    glassSurface = Color(0xE8FFFFFF),
    glassSurfaceStrong = Color(0xFFFFFFFF),
    glassBorder = GlacierBorder,
    glassBorderSubtle = GlacierBorderSubtle,
    glowCyan = LightTertiary,
    glowPurple = LightSecondary,
    glowBlue = LightPrimary,
    success = Color(0xFF059669),
    warning = Color(0xFFD97706),
    textTertiary = TextTertiaryLight,
    codeBackground = Color(0xFF0F172A),
    userBubble = LightPrimary,
    aiBubble = Color(0xFFFFFFFF),
    navBarBackground = Color(0xF2FFFFFF),
)

val LocalSmartAiColors = staticCompositionLocalOf { DarkExtendedColors }

private val DarkColorScheme = darkColorScheme(
    primary = NeonBlueSoft,
    onPrimary = NavyDeep,
    primaryContainer = Color(0xFF1E3A8A),
    onPrimaryContainer = TextPrimaryDark,
    secondary = NeonViolet,
    onSecondary = NavyDeep,
    secondaryContainer = Color(0xFF4C1D95),
    onSecondaryContainer = TextPrimaryDark,
    tertiary = NeonCyan,
    onTertiary = NavyDeep,
    background = NavyDeep,
    onBackground = TextPrimaryDark,
    surface = NavyBase,
    onSurface = TextPrimaryDark,
    surfaceVariant = NavySurfaceElevated,
    onSurfaceVariant = TextSecondaryDark,
    outline = NavyBorder,
    outlineVariant = NavyBorderSubtle,
    error = NeonRose,
    onError = Color.White,
)

private val LightColorScheme = lightColorScheme(
    primary = LightPrimary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDBEAFE),
    onPrimaryContainer = Color(0xFF1E3A8A),
    secondary = LightSecondary,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFEDE9FE),
    onSecondaryContainer = Color(0xFF4C1D95),
    tertiary = LightTertiary,
    onTertiary = Color.White,
    background = GlacierBackground,
    onBackground = TextPrimaryLight,
    surface = GlacierSurface,
    onSurface = TextPrimaryLight,
    surfaceVariant = GlacierSurfaceElevated,
    onSurfaceVariant = TextSecondaryLight,
    outline = GlacierBorder,
    outlineVariant = GlacierBorderSubtle,
    error = Color(0xFFDC2626),
    onError = Color.White,
)

private val AppShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

object SmartAiTheme {
    val colors: SmartAiExtendedColors
        @Composable get() = LocalSmartAiColors.current
}

@Composable
fun SmartAITheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    content: @Composable () -> Unit,
) {
    val useDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val colorScheme = if (useDark) DarkColorScheme else LightColorScheme
    val extendedColors = if (useDark) DarkExtendedColors else LightExtendedColors

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = !useDark
                    isAppearanceLightNavigationBars = !useDark
                }
            }
        }
    }

    CompositionLocalProvider(LocalSmartAiColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = AppShapes,
            content = content,
        )
    }
}
