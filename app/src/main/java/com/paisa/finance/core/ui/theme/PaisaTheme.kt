package com.paisa.finance.core.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class PaisaExtendedColors(
    val isDark: Boolean,
    val backgroundBase: Color,
    val backgroundGlowPrimary: Color,
    val backgroundGlowSecondary: Color,
    val glassSurface: Color,
    val glassSurfaceStrong: Color,
    val glassSurfaceSubtle: Color,
    val glassBorderTop: Color,
    val glassBorderBottom: Color,
    val income: Color,
    val expense: Color,
    val transfer: Color,
    val warning: Color,
    val emeraldAccent: Color,
    val forestAccent: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    val shimmerBase: Color,
    val shimmerHighlight: Color,
    val navBarSurface: Color
)

private val DarkExtended = PaisaExtendedColors(
    isDark = true,
    backgroundBase = ObsidianBase,
    backgroundGlowPrimary = Color(0xFF0E3B2B),
    backgroundGlowSecondary = Color(0xFF102420),
    glassSurface = Color(0xFF14201B).copy(alpha = 0.72f),
    glassSurfaceStrong = Color(0xFF162720).copy(alpha = 0.88f),
    glassSurfaceSubtle = Color(0xFFFFFFFF).copy(alpha = 0.055f),
    glassBorderTop = Color(0xFFFFFFFF).copy(alpha = 0.19f),
    glassBorderBottom = Color(0xFF22C58B).copy(alpha = 0.10f),
    income = IncomeEmerald,
    expense = ExpenseCoral,
    transfer = TransferSky,
    warning = WarningAmber,
    emeraldAccent = EmeraldBright,
    forestAccent = ForestPrimary,
    textPrimary = TextPrimaryDark,
    textSecondary = TextSecondaryDark,
    textTertiary = TextTertiaryDark,
    shimmerBase = Color(0xFF14201B),
    shimmerHighlight = Color(0xFF243A31),
    navBarSurface = Color(0xFF0E1714).copy(alpha = 0.92f)
)

private val LightExtended = PaisaExtendedColors(
    isDark = false,
    backgroundBase = WarmWhiteBg,
    backgroundGlowPrimary = Color(0xFFD6EDE2),
    backgroundGlowSecondary = Color(0xFFE7EFEA),
    glassSurface = WarmWhiteSurface.copy(alpha = 0.82f),
    glassSurfaceStrong = WarmWhiteSurface.copy(alpha = 0.95f),
    glassSurfaceSubtle = Color(0xFF0F5A3E).copy(alpha = 0.055f),
    glassBorderTop = Color(0xFFFFFFFF).copy(alpha = 0.95f),
    glassBorderBottom = SageBorderLight.copy(alpha = 0.80f),
    income = IncomeEmeraldDark,
    expense = ExpenseCoralDark,
    transfer = TransferSkyDark,
    warning = WarningAmberDark,
    emeraldAccent = ForestLight,
    forestAccent = ForestPrimary,
    textPrimary = TextPrimaryLight,
    textSecondary = TextSecondaryLight,
    textTertiary = TextTertiaryLight,
    shimmerBase = Color(0xFFE3ECE7),
    shimmerHighlight = Color(0xFFF3F8F5),
    navBarSurface = WarmWhiteSurface.copy(alpha = 0.94f)
)

private val DarkColorScheme = darkColorScheme(
    primary = EmeraldBright,
    onPrimary = Color(0xFF042216),
    primaryContainer = EmeraldMuted,
    onPrimaryContainer = EmeraldSoft,
    secondary = ForestLight,
    onSecondary = TextPrimaryDark,
    secondaryContainer = CharcoalSoft,
    onSecondaryContainer = TextPrimaryDark,
    tertiary = TransferSky,
    background = ObsidianBase,
    onBackground = TextPrimaryDark,
    surface = CharcoalDeep,
    onSurface = TextPrimaryDark,
    surfaceVariant = CharcoalElevated,
    onSurfaceVariant = TextSecondaryDark,
    error = ExpenseCoral,
    onError = Color(0xFF2A0909),
    outline = Color(0xFF2A3B33)
)

private val LightColorScheme = lightColorScheme(
    primary = ForestPrimary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD3EFE2),
    onPrimaryContainer = ForestDark,
    secondary = ForestLight,
    onSecondary = Color.White,
    secondaryContainer = SoftSageSurface,
    onSecondaryContainer = TextPrimaryLight,
    tertiary = TransferSkyDark,
    background = WarmWhiteBg,
    onBackground = TextPrimaryLight,
    surface = WarmWhiteSurface,
    onSurface = TextPrimaryLight,
    surfaceVariant = SoftSageSurface,
    onSurfaceVariant = TextSecondaryLight,
    error = ExpenseCoralDark,
    onError = Color.White,
    outline = SageBorderLight
)

val LocalPaisaColors = staticCompositionLocalOf { DarkExtended }

object PaisaTheme {
    val colors: PaisaExtendedColors
        @Composable get() = LocalPaisaColors.current
}

enum class ThemePreference { SYSTEM, DARK, LIGHT }

@Composable
fun PaisaAppTheme(
    themePreference: ThemePreference = ThemePreference.DARK,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themePreference) {
        ThemePreference.DARK -> true
        ThemePreference.LIGHT -> false
        ThemePreference.SYSTEM -> isSystemInDarkTheme()
    }
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val extended = if (darkTheme) DarkExtended else LightExtended

    CompositionLocalProvider(LocalPaisaColors provides extended) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = PaisaTypography,
            shapes = PaisaShapes,
            content = content
        )
    }
}
