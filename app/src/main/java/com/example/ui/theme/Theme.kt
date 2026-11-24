package com.example.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

val LocalFocusPalette = staticCompositionLocalOf {
    paletteForTheme(FocusAppTheme.GLASS_OBSIDIAN)
}

val FocusShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun FocusTheme(
    appTheme: FocusAppTheme = FocusAppTheme.GLASS_OBSIDIAN,
    content: @Composable () -> Unit
) {
    val target = paletteForTheme(appTheme)
    val animSpec = tween<Color>(durationMillis = 280)

    val canvas by animateColorAsState(target.canvas, animSpec, label = "theme_canvas")
    val surface by animateColorAsState(target.surface, animSpec, label = "theme_surface")
    val elevated by animateColorAsState(target.elevated, animSpec, label = "theme_elevated")
    val glassHighlight by animateColorAsState(target.glassHighlight, animSpec, label = "theme_highlight")
    val border by animateColorAsState(target.border, animSpec, label = "theme_border")
    val accent by animateColorAsState(target.accent, animSpec, label = "theme_accent")
    val accentDeep by animateColorAsState(target.accentDeep, animSpec, label = "theme_accent_deep")
    val inkPrimary by animateColorAsState(target.inkPrimary, animSpec, label = "theme_ink_primary")
    val inkSecondary by animateColorAsState(target.inkSecondary, animSpec, label = "theme_ink_secondary")

    val animatedPalette = target.copy(
        canvas = canvas,
        surface = surface,
        elevated = elevated,
        glassHighlight = glassHighlight,
        border = border,
        accent = accent,
        accentDeep = accentDeep,
        inkPrimary = inkPrimary,
        inkSecondary = inkSecondary
    )

    val colorScheme = if (target.isLight) {
        lightColorScheme(
            primary = animatedPalette.accent,
            onPrimary = Color.White,
            primaryContainer = animatedPalette.accentSoft,
            onPrimaryContainer = animatedPalette.accentDeep,
            secondary = animatedPalette.coral,
            onSecondary = Color.White,
            secondaryContainer = animatedPalette.coralContainer,
            onSecondaryContainer = animatedPalette.coral,
            tertiary = animatedPalette.gold,
            onTertiary = Color.White,
            tertiaryContainer = animatedPalette.goldContainer,
            onTertiaryContainer = animatedPalette.gold,
            background = animatedPalette.canvas,
            onBackground = animatedPalette.inkPrimary,
            surface = animatedPalette.surface,
            onSurface = animatedPalette.inkPrimary,
            surfaceVariant = animatedPalette.elevated,
            onSurfaceVariant = animatedPalette.inkSecondary,
            outline = animatedPalette.border,
            outlineVariant = animatedPalette.border.copy(alpha = 0.6f),
            error = animatedPalette.coral,
            onError = Color.White
        )
    } else {
        darkColorScheme(
            primary = animatedPalette.accent,
            onPrimary = Color.White,
            primaryContainer = animatedPalette.accentDeep.copy(alpha = 0.32f),
            onPrimaryContainer = animatedPalette.accentSoft,
            secondary = animatedPalette.coral,
            onSecondary = Color.White,
            secondaryContainer = animatedPalette.coralContainer,
            onSecondaryContainer = Color(0xFFFFB4C6),
            tertiary = animatedPalette.gold,
            onTertiary = Color(0xFF261900),
            tertiaryContainer = animatedPalette.goldContainer,
            onTertiaryContainer = Color(0xFFFFE29E),
            background = animatedPalette.canvas,
            onBackground = animatedPalette.inkPrimary,
            surface = animatedPalette.surface,
            onSurface = animatedPalette.inkPrimary,
            surfaceVariant = animatedPalette.elevated,
            onSurfaceVariant = animatedPalette.inkSecondary,
            outline = animatedPalette.border,
            outlineVariant = animatedPalette.border.copy(alpha = 0.55f),
            error = animatedPalette.coral,
            onError = Color.White,
            errorContainer = animatedPalette.coralContainer,
            onErrorContainer = Color(0xFFFFC2CE)
        )
    }

    CompositionLocalProvider(LocalFocusPalette provides animatedPalette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = FocusTypography,
            shapes = FocusShapes,
            content = content
        )
    }
}
