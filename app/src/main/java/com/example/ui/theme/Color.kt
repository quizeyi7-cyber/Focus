package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Default Glass Obsidian legacy tokens (kept for compatibility & previews)
val ObsidianCanvas = Color(0xFF070712)
val DeepIndigoSurface = Color(0xFF111024)
val ElevatedIndigoCard = Color(0xFF181732)
val GlassCardHighlight = Color(0xFF252348)
val SoftIndigoBorder = Color(0xFF2F2B5A)
val SpecularTopBorder = Color(0x40FFFFFF)

val RoyalViolet = Color(0xFF8372FF)
val DeepRoyalViolet = Color(0xFF4F38E6)
val SoftLavenderGlow = Color(0xFFC4BCFF)

val CoralFocus = Color(0xFFFF4D7D)
val CoralWarm = Color(0xFFFF867C)
val CoralContainer = Color(0xFF351326)

val GoldArrow = Color(0xFFFFC95C)
val GoldContainer = Color(0xFF362810)

val EmeraldShield = Color(0xFF38E8A8)
val EmeraldContainer = Color(0xFF0E3228)

val PearlInk = Color(0xFFF7F6FF)
val MutedLavenderInk = Color(0xFFACA6D4)
val SubtleInk = Color(0xFF746E9B)

val LightPorcelainCanvas = Color(0xFFF3F5FA)
val LightCardSurface = Color(0xFFFFFFFF)
val LightElevatedSurface = Color(0xFFE8ECF6)
val LightInkPrimary = Color(0xFF111427)
val LightInkSecondary = Color(0xFF535B78)

/**
 * Curated Apple-grade themes selectable in Settings with instant reactive transitions.
 */
enum class FocusAppTheme(
    val id: String,
    val displayName: String,
    val subtitle: String,
    val isLight: Boolean
) {
    GLASS_OBSIDIAN(
        id = "glass_obsidian",
        displayName = "Glass Obsidian",
        subtitle = "Deep obsidian glass & luminous violet",
        isLight = false
    ),
    IOS_MIDNIGHT(
        id = "ios_midnight",
        displayName = "iOS Midnight",
        subtitle = "Apple space slate & electric sapphire",
        isLight = false
    ),
    EMERALD_FOREST(
        id = "emerald_forest",
        displayName = "Emerald Zen",
        subtitle = "Calm pine obsidian & radiant mint",
        isLight = false
    ),
    AURORA_ROSE(
        id = "aurora_rose",
        displayName = "Aurora Rose",
        subtitle = "Velvet plum night & warm rose-gold",
        isLight = false
    ),
    ARCTIC_FROST(
        id = "arctic_frost",
        displayName = "Arctic Frost",
        subtitle = "Crisp light frosted iOS glass",
        isLight = true
    );

    companion object {
        fun fromId(id: String?): FocusAppTheme {
            return entries.firstOrNull { it.id == id } ?: GLASS_OBSIDIAN
        }
    }
}

data class FocusPalette(
    val isLight: Boolean,
    val canvas: Color,
    val surface: Color,
    val elevated: Color,
    val glassHighlight: Color,
    val border: Color,
    val specularBorder: Color,
    val accent: Color,
    val accentDeep: Color,
    val accentSoft: Color,
    val coral: Color,
    val coralContainer: Color,
    val gold: Color,
    val goldContainer: Color,
    val emerald: Color,
    val emeraldContainer: Color,
    val inkPrimary: Color,
    val inkSecondary: Color,
    val inkSubtle: Color,
    val navBarSurface: Color,
    val dockSurface: Color
)

fun paletteForTheme(theme: FocusAppTheme): FocusPalette = when (theme) {
    FocusAppTheme.GLASS_OBSIDIAN -> FocusPalette(
        isLight = false,
        canvas = Color(0xFF070712),
        surface = Color(0xFF111024),
        elevated = Color(0xFF181732),
        glassHighlight = Color(0xFF252348),
        border = Color(0xFF2F2B5A),
        specularBorder = Color(0x42FFFFFF),
        accent = Color(0xFF8372FF),
        accentDeep = Color(0xFF4F38E6),
        accentSoft = Color(0xFFC4BCFF),
        coral = Color(0xFFFF4D7D),
        coralContainer = Color(0xFF351326),
        gold = Color(0xFFFFC95C),
        goldContainer = Color(0xFF362810),
        emerald = Color(0xFF38E8A8),
        emeraldContainer = Color(0xFF0E3228),
        inkPrimary = Color(0xFFF7F6FF),
        inkSecondary = Color(0xFFACA6D4),
        inkSubtle = Color(0xFF746E9B),
        navBarSurface = Color(0xEB111024),
        dockSurface = Color(0xCC1B1938)
    )

    FocusAppTheme.IOS_MIDNIGHT -> FocusPalette(
        isLight = false,
        canvas = Color(0xFF050A14),
        surface = Color(0xFF0D1526),
        elevated = Color(0xFF142038),
        glassHighlight = Color(0xFF1E3152),
        border = Color(0xFF243B63),
        specularBorder = Color(0x45FFFFFF),
        accent = Color(0xFF3B9EFF),
        accentDeep = Color(0xFF0A6BFF),
        accentSoft = Color(0xFFA6D4FF),
        coral = Color(0xFFFF5E78),
        coralContainer = Color(0xFF381422),
        gold = Color(0xFFFFCF5C),
        goldContainer = Color(0xFF362A10),
        emerald = Color(0xFF30E8A0),
        emeraldContainer = Color(0xFF0C3327),
        inkPrimary = Color(0xFFF4F8FF),
        inkSecondary = Color(0xFFA2B6D6),
        inkSubtle = Color(0xFF687E9F),
        navBarSurface = Color(0xEB0D1526),
        dockSurface = Color(0xCC162440)
    )

    FocusAppTheme.EMERALD_FOREST -> FocusPalette(
        isLight = false,
        canvas = Color(0xFF05110E),
        surface = Color(0xFF0C1E19),
        elevated = Color(0xFF122C25),
        glassHighlight = Color(0xFF1B3F35),
        border = Color(0xFF214D40),
        specularBorder = Color(0x3DFFFFFF),
        accent = Color(0xFF2EE6A6),
        accentDeep = Color(0xFF0EA574),
        accentSoft = Color(0xFFA5F7DA),
        coral = Color(0xFFFF6B7A),
        coralContainer = Color(0xFF3A161E),
        gold = Color(0xFFFFD166),
        goldContainer = Color(0xFF362B11),
        emerald = Color(0xFF47F2B8),
        emeraldContainer = Color(0xFF0E3A2C),
        inkPrimary = Color(0xFFF2FFF9),
        inkSecondary = Color(0xFF9AC9B8),
        inkSubtle = Color(0xFF608B7C),
        navBarSurface = Color(0xEB0C1E19),
        dockSurface = Color(0xCC15342B)
    )

    FocusAppTheme.AURORA_ROSE -> FocusPalette(
        isLight = false,
        canvas = Color(0xFF120814),
        surface = Color(0xFF1E0F22),
        elevated = Color(0xFF2A1630),
        glassHighlight = Color(0xFF3B2143),
        border = Color(0xFF4B2B54),
        specularBorder = Color(0x40FFFFFF),
        accent = Color(0xFFFF6B9D),
        accentDeep = Color(0xFFD93670),
        accentSoft = Color(0xFFFFBED4),
        coral = Color(0xFFFF5A6E),
        coralContainer = Color(0xFF421423),
        gold = Color(0xFFFFC978),
        goldContainer = Color(0xFF3C2812),
        emerald = Color(0xFF43E8B0),
        emeraldContainer = Color(0xFF11362B),
        inkPrimary = Color(0xFFFFF5FA),
        inkSecondary = Color(0xFFD4ACC0),
        inkSubtle = Color(0xFF966E84),
        navBarSurface = Color(0xEB1E0F22),
        dockSurface = Color(0xCC311A38)
    )

    FocusAppTheme.ARCTIC_FROST -> FocusPalette(
        isLight = true,
        canvas = Color(0xFFF2F4FA),
        surface = Color(0xFFFFFFFF),
        elevated = Color(0xFFEAF0FA),
        glassHighlight = Color(0xFFFFFFFF),
        border = Color(0xFFD4DEEE),
        specularBorder = Color(0xCCFFFFFF),
        accent = Color(0xFF007AFF),
        accentDeep = Color(0xFF0055D4),
        accentSoft = Color(0xFFD9EAFF),
        coral = Color(0xFFE5395F),
        coralContainer = Color(0xFFFFE5EC),
        gold = Color(0xFFD48806),
        goldContainer = Color(0xFFFFF3D6),
        emerald = Color(0xFF12A16E),
        emeraldContainer = Color(0xFFDCF8ED),
        inkPrimary = Color(0xFF10162B),
        inkSecondary = Color(0xFF535E7A),
        inkSubtle = Color(0xFF7D88A3),
        navBarSurface = Color(0xF5FFFFFF),
        dockSurface = Color(0xE8FFFFFF)
    )
}
