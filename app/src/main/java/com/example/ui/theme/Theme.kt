package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val FocusDarkColorScheme = darkColorScheme(
    primary = RoyalViolet,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF28205C),
    onPrimaryContainer = SoftLavenderGlow,
    secondary = CoralFocus,
    onSecondary = Color.White,
    secondaryContainer = CoralContainer,
    onSecondaryContainer = Color(0xFFFFB4C6),
    tertiary = GoldArrow,
    onTertiary = Color(0xFF261900),
    tertiaryContainer = GoldContainer,
    onTertiaryContainer = Color(0xFFFFE29E),
    background = ObsidianCanvas,
    onBackground = PearlInk,
    surface = DeepIndigoSurface,
    onSurface = PearlInk,
    surfaceVariant = ElevatedIndigoCard,
    onSurfaceVariant = MutedLavenderInk,
    outline = SoftIndigoBorder,
    outlineVariant = Color(0xFF231F40),
    error = Color(0xFFFF5E7E),
    onError = Color.White,
    errorContainer = Color(0xFF471626),
    onErrorContainer = Color(0xFFFFC2CE)
)

private val FocusLightColorScheme = lightColorScheme(
    primary = DeepRoyalViolet,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE7E3FF),
    onPrimaryContainer = Color(0xFF1B1065),
    secondary = CoralFocus,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFE0E8),
    onSecondaryContainer = Color(0xFF5D0A25),
    tertiary = Color(0xFFD1860F),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFEFC9),
    onTertiaryContainer = Color(0xFF3E2600),
    background = LightPorcelainCanvas,
    onBackground = LightInkPrimary,
    surface = LightCardSurface,
    onSurface = LightInkPrimary,
    surfaceVariant = LightElevatedSurface,
    onSurfaceVariant = LightInkSecondary,
    outline = Color(0xFFD4CFE8),
    outlineVariant = Color(0xFFE5E2F2),
    error = Color(0xFFD92D55),
    onError = Color.White
)

val FocusShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun FocusTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) FocusDarkColorScheme else FocusLightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = FocusTypography,
        shapes = FocusShapes,
        content = content
    )
}
