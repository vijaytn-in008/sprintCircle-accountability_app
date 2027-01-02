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

/**
 * The 5 dynamic dark-glass palettes. Each palette drives app UI tokens,
 * the Binary Incursion hero spheres, shooting stars, and the launcher icon.
 */
enum class AccentStyle(
    val label: String,
    val displayName: String,
    val bgHex: Color,
    val cardHex: Color,
    val primaryHex: Color,
    val secondaryHex: Color,
    val textHex: Color,
    val aliasSuffix: String
) {
    VIOLET_OBSIDIAN(
        label = "Violet",
        displayName = "Violet × Obsidian",
        bgHex = Color(0xFF0A0812),
        cardHex = Color(0xBF161224), // 75% alpha
        primaryHex = Color(0xFFA78BFA),
        secondaryHex = Color(0xFFC4B5FD),
        textHex = Color(0xFFF5F3FF),
        aliasSuffix = "VioletAlias"
    ),
    CRIMSON_CHARCOAL(
        label = "Crimson",
        displayName = "Crimson × Charcoal",
        bgHex = Color(0xFF0D0B0E),
        cardHex = Color(0xBF1B161B),
        primaryHex = Color(0xFFF43F5E),
        secondaryHex = Color(0xFFFB7185),
        textHex = Color(0xFFF6F2EB),
        aliasSuffix = "CrimsonAlias"
    ),
    EMERALD_MIDNIGHT(
        label = "Emerald",
        displayName = "Emerald × Midnight",
        bgHex = Color(0xFF07100D),
        cardHex = Color(0xBF10201A),
        primaryHex = Color(0xFF10B981),
        secondaryHex = Color(0xFF34D399),
        textHex = Color(0xFFECFDF5),
        aliasSuffix = "EmeraldAlias"
    ),
    AMBER_GRAPHITE(
        label = "Amber",
        displayName = "Amber × Graphite",
        bgHex = Color(0xFF0E0D0B),
        cardHex = Color(0xBF1D1A15),
        primaryHex = Color(0xFFF59E0B),
        secondaryHex = Color(0xFFFBBF24),
        textHex = Color(0xFFFEF9EF),
        aliasSuffix = "AmberAlias"
    ),
    COBALT_NAVY(
        label = "Cobalt",
        displayName = "Cobalt × Deep Navy",
        bgHex = Color(0xFF060B16),
        cardHex = Color(0xBF0F1A2E),
        primaryHex = Color(0xFF2563EB),
        secondaryHex = Color(0xFF60A5FA),
        textHex = Color(0xFFF0F6FF),
        aliasSuffix = "CobaltAlias"
    );

    companion object {
        fun fromRaw(raw: String?): AccentStyle {
            if (raw.isNullOrBlank()) return VIOLET_OBSIDIAN
            return when (raw.uppercase()) {
                "LIQUID_PINK_RED" -> CRIMSON_CHARCOAL
                "CALM_EMERALD" -> EMERALD_MIDNIGHT
                else -> entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: VIOLET_OBSIDIAN
            }
        }
    }
}

/**
 * Primary SprintCircle semantic design tokens.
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

private fun buildDarkPaletteTokens(style: AccentStyle): SprintTokens {
    val bg = style.bgHex
    val card = style.cardHex
    val primary = style.primaryHex
    val secondary = style.secondaryHex
    val text = style.textHex
    val subtleDivider = text.copy(alpha = 0.12f)
    return SprintTokens(
        isDark = true,
        bgPrimary = bg,
        bgSecondary = Color(
            red = (bg.red + 0.03f).coerceAtMost(1f),
            green = (bg.green + 0.03f).coerceAtMost(1f),
            blue = (bg.blue + 0.04f).coerceAtMost(1f),
            alpha = 1f
        ),
        surface = card,
        surfaceVariant = text.copy(alpha = 0.08f),
        divider = subtleDivider,
        textPrimary = text,
        textSecondary = text.copy(alpha = 0.68f),
        accent = primary,
        accentSecondary = secondary,
        accentSubtle = primary.copy(alpha = 0.16f),
        success = Color(0xFF34D399),
        successSubtle = Color(0x2234D399),
        warning = Color(0xFFFBBF24),
        warningSubtle = Color(0x22FBBF24),
        danger = Color(0xFFFF5C6C),
        dangerSubtle = Color(0x24FF5C6C),
        heatmapLevels = listOf(
            text.copy(alpha = 0.07f),
            primary.copy(alpha = 0.25f),
            primary.copy(alpha = 0.50f),
            primary.copy(alpha = 0.75f),
            primary
        ),
        ringBrush = Brush.sweepGradient(listOf(primary, secondary, primary.copy(alpha = 0.7f), primary))
    )
}

private fun buildLightPaletteTokens(style: AccentStyle): SprintTokens {
    val primary = style.primaryHex
    val secondary = style.secondaryHex
    return SprintTokens(
        isDark = false,
        bgPrimary = WarmLightBgPrimary,
        bgSecondary = WarmLightBgSecondary,
        surface = WarmLightSurface,
        surfaceVariant = WarmLightSurfaceVariant,
        divider = WarmLightDivider,
        textPrimary = WarmLightTextPrimary,
        textSecondary = WarmLightTextSecondary,
        accent = primary,
        accentSecondary = secondary,
        accentSubtle = primary.copy(alpha = 0.14f),
        success = LightSprintEmerald,
        successSubtle = Color(0x18159A70),
        warning = LightSprintAmber,
        warningSubtle = Color(0x1CC4821D),
        danger = LightSprintDanger,
        dangerSubtle = Color(0x18D92D42),
        heatmapLevels = listOf(
            Color(0xFFEEE8EE),
            primary.copy(alpha = 0.22f),
            primary.copy(alpha = 0.45f),
            primary.copy(alpha = 0.70f),
            primary
        ),
        ringBrush = Brush.sweepGradient(listOf(primary, secondary, primary))
    )
}

private fun SprintTokens.toCompatGlass(): LiquidGlassTokens = LiquidGlassTokens(
    isDark = isDark,
    glassSurface = surface,
    glassSurfaceStrong = bgSecondary,
    glassBorderStart = divider,
    glassBorderEnd = divider,
    orbPink = accent.copy(alpha = if (isDark) 0.13f else 0.06f),
    orbRed = accentSecondary.copy(alpha = if (isDark) 0.09f else 0.04f),
    orbRose = Color.Transparent,
    primaryGradient = Brush.horizontalGradient(listOf(accent, accentSecondary)),
    subtleGradient = Brush.linearGradient(listOf(accentSubtle, accentSubtle)),
    cardBorderGradient = Brush.linearGradient(listOf(divider, divider)),
    pursueChipBg = accentSubtle,
    pursueChipFg = accent,
    quitChipBg = warningSubtle,
    quitChipFg = warning,
    gridDoneBg = accent,
    gridDoneFg = Color.White,
    gridEmptyBg = surfaceVariant
)

private val DefaultDarkTokens = buildDarkPaletteTokens(AccentStyle.VIOLET_OBSIDIAN)

val LocalSprintTokens = staticCompositionLocalOf { DefaultDarkTokens }
val LocalLiquidGlass = staticCompositionLocalOf { DefaultDarkTokens.toCompatGlass() }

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
    accentStyle: AccentStyle = AccentStyle.VIOLET_OBSIDIAN,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val sprintTokens = if (darkTheme) buildDarkPaletteTokens(accentStyle) else buildLightPaletteTokens(accentStyle)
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
