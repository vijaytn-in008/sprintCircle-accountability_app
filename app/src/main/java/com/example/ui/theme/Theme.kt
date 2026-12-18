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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

enum class ThemeMode {
    SYSTEM, LIGHT, DARK
}

enum class AccentStyle(val label: String) {
    LIQUID_PINK_RED("Sprint Pink"),
    CALM_EMERALD("Calm Emerald")
}

/**
 * Primary SprintCircle semantic design tokens (Linear / Notion / Apple Fitness precision).
 */
@Immutable
data class SprintTokens(
    val isDark: Boolean,
    val bgPrimary: Color,
    val bgSecondary: Color,
    val surface: Color,
    val surfaceVariant: Color,
    val divider: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val accent: Color,
    val accentSecondary: Color,
    val accentSubtle: Color,
    val success: Color,
    val successSubtle: Color,
    val warning: Color,
    val warningSubtle: Color,
    val danger: Color,
    val dangerSubtle: Color,
    val heatmapLevels: List<Color>,
    val ringBrush: Brush
)

/**
 * Compatibility bridge for existing components referencing LocalLiquidGlass.
 * Refined to match the crisp, restrained SprintCircle visual system.
 */
@Immutable
data class LiquidGlassTokens(
    val isDark: Boolean,
    val glassSurface: Color,
    val glassSurfaceStrong: Color,
    val glassBorderStart: Color,
    val glassBorderEnd: Color,
    val orbPink: Color,
    val orbRed: Color,
    val orbRose: Color,
    val primaryGradient: Brush,
    val subtleGradient: Brush,
    val cardBorderGradient: Brush,
    val pursueChipBg: Color,
    val pursueChipFg: Color,
    val quitChipBg: Color,
    val quitChipFg: Color,
    val gridDoneBg: Color,
    val gridDoneFg: Color,
    val gridEmptyBg: Color,
)

private val EmeraldDarkPrimary = Color(0xFF32C99A)
private val EmeraldDarkSecondary = Color(0xFF22B8A6)
private val EmeraldLightPrimary = Color(0xFF14966D)
private val EmeraldLightSecondary = Color(0xFF0E877B)

private val DarkPinkTokens = SprintTokens(
    isDark = true,
    bgPrimary = PlumBgPrimary,
    bgSecondary = PlumBgSecondary,
    surface = PlumSurface,
    surfaceVariant = PlumSurfaceVariant,
    divider = PlumDivider,
    textPrimary = PlumTextPrimary,
    textSecondary = PlumTextSecondary,
    accent = SprintPink,
    accentSecondary = SprintCoral,
    accentSubtle = Color(0x24FF3478),
    success = SprintEmerald,
    successSubtle = Color(0x2032C99A),
    warning = SprintAmber,
    warningSubtle = Color(0x22F2B75D),
    danger = SprintDanger,
    dangerSubtle = Color(0x24FF5C6C),
    heatmapLevels = listOf(
        Color(0xFF251D2E), // 0%
        Color(0xFF561D39), // 1-33%
        Color(0xFF8F2250), // 34-66%
        Color(0xFFC92964), // 67-99%
        Color(0xFFFF3478)  // 100%
    ),
    ringBrush = Brush.sweepGradient(listOf(SprintPink, SprintCoral, Color(0xFFFF6BA3), SprintPink))
)

private val LightPinkTokens = SprintTokens(
    isDark = false,
    bgPrimary = WarmLightBgPrimary,
    bgSecondary = WarmLightBgSecondary,
    surface = WarmLightSurface,
    surfaceVariant = WarmLightSurfaceVariant,
    divider = WarmLightDivider,
    textPrimary = WarmLightTextPrimary,
    textSecondary = WarmLightTextSecondary,
    accent = LightSprintPink,
    accentSecondary = LightSprintCoral,
    accentSubtle = Color(0x24E02064),
    success = LightSprintEmerald,
    successSubtle = Color(0x18159A70),
    warning = LightSprintAmber,
    warningSubtle = Color(0x1CC4821D),
    danger = LightSprintDanger,
    dangerSubtle = Color(0x18D92D42),
    heatmapLevels = listOf(
        Color(0xFFEEE8EE), // 0%
        Color(0xFFFBC9DB), // 1-33%
        Color(0xFFF58BB1), // 34-66%
        Color(0xFFEC4E86), // 67-99%
        Color(0xFFE02064)  // 100%
    ),
    ringBrush = Brush.sweepGradient(listOf(LightSprintPink, LightSprintCoral, Color(0xFFF0558B), LightSprintPink))
)

private val DarkEmeraldTokens = DarkPinkTokens.copy(
    accent = EmeraldDarkPrimary,
    accentSecondary = EmeraldDarkSecondary,
    accentSubtle = Color(0x2432C99A),
    heatmapLevels = listOf(
        Color(0xFF22222C),
        Color(0xFF1A433B),
        Color(0xFF1E6E5B),
        Color(0xFF259D7D),
        Color(0xFF32C99A)
    ),
    ringBrush = Brush.sweepGradient(listOf(EmeraldDarkPrimary, EmeraldDarkSecondary, Color(0xFF6CE5BD), EmeraldDarkPrimary))
)

private val LightEmeraldTokens = LightPinkTokens.copy(
    accent = EmeraldLightPrimary,
    accentSecondary = EmeraldLightSecondary,
    accentSubtle = Color(0x2414966D),
    heatmapLevels = listOf(
        Color(0xFFEBEFEF),
        Color(0xFFBDEBD9),
        Color(0xFF79D4B3),
        Color(0xFF3CB78D),
        Color(0xFF14966D)
    ),
    ringBrush = Brush.sweepGradient(listOf(EmeraldLightPrimary, EmeraldLightSecondary, Color(0xFF3CB78D), EmeraldLightPrimary))
)

private fun SprintTokens.toCompatGlass(): LiquidGlassTokens = LiquidGlassTokens(
    isDark = isDark,
    glassSurface = surface,
    glassSurfaceStrong = bgSecondary,
    glassBorderStart = divider,
    glassBorderEnd = divider,
    orbPink = accent.copy(alpha = if (isDark) 0.11f else 0.06f),
    orbRed = accentSecondary.copy(alpha = if (isDark) 0.08f else 0.04f),
    orbRose = Color.Transparent,
    primaryGradient = Brush.horizontalGradient(listOf(accent, accentSecondary)),
    subtleGradient = Brush.linearGradient(listOf(accentSubtle, accentSubtle)),
    cardBorderGradient = Brush.linearGradient(listOf(divider, divider)),
    pursueChipBg = accentSubtle,
    pursueChipFg = accent,
    quitChipBg = warningSubtle,
    quitChipFg = warning,
    gridDoneBg = accent,
    gridDoneFg = if (isDark && accent == EmeraldDarkPrimary) Color(0xFF0A1D17) else Color.White,
    gridEmptyBg = surfaceVariant
)

val LocalSprintTokens = staticCompositionLocalOf { DarkPinkTokens }
val LocalLiquidGlass = staticCompositionLocalOf { DarkPinkTokens.toCompatGlass() }

private fun buildDarkScheme(tokens: SprintTokens) = darkColorScheme(
    primary = tokens.accent,
    onPrimary = Color.White,
    primaryContainer = tokens.accentSubtle,
    onPrimaryContainer = tokens.textPrimary,
    secondary = tokens.accentSecondary,
    onSecondary = Color.White,
    secondaryContainer = tokens.surfaceVariant,
    onSecondaryContainer = tokens.textPrimary,
    tertiary = tokens.success,
    onTertiary = Color(0xFF071E17),
    background = tokens.bgPrimary,
    onBackground = tokens.textPrimary,
    surface = tokens.surface,
    onSurface = tokens.textPrimary,
    surfaceVariant = tokens.surfaceVariant,
    onSurfaceVariant = tokens.textSecondary,
    outline = tokens.divider,
    outlineVariant = tokens.divider,
    error = tokens.danger,
    onError = Color.White
)

private fun buildLightScheme(tokens: SprintTokens) = lightColorScheme(
    primary = tokens.accent,
    onPrimary = Color.White,
    primaryContainer = tokens.accentSubtle,
    onPrimaryContainer = tokens.accent,
    secondary = tokens.accentSecondary,
    onSecondary = Color.White,
    secondaryContainer = tokens.accentSubtle,
    onSecondaryContainer = tokens.accent,
    tertiary = tokens.success,
    onTertiary = Color.White,
    background = tokens.bgPrimary,
    onBackground = tokens.textPrimary,
    surface = tokens.surface,
    onSurface = tokens.textPrimary,
    surfaceVariant = tokens.surfaceVariant,
    onSurfaceVariant = tokens.textSecondary,
    outline = tokens.divider,
    outlineVariant = tokens.divider,
    error = tokens.danger,
    onError = Color.White
)

val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun SprintCircleTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    accentStyle: AccentStyle = AccentStyle.LIQUID_PINK_RED,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val sprintTokens = when (accentStyle) {
        AccentStyle.LIQUID_PINK_RED -> if (darkTheme) DarkPinkTokens else LightPinkTokens
        AccentStyle.CALM_EMERALD -> if (darkTheme) DarkEmeraldTokens else LightEmeraldTokens
    }

    val colorScheme = if (darkTheme) buildDarkScheme(sprintTokens) else buildLightScheme(sprintTokens)

    CompositionLocalProvider(
        LocalSprintTokens provides sprintTokens,
        LocalLiquidGlass provides sprintTokens.toCompatGlass(),
        androidx.compose.material3.LocalContentColor provides sprintTokens.textPrimary
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = AppShapes,
            content = content
        )
    }
}
