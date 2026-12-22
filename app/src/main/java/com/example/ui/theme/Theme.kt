package com.example.ui.theme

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

@Immutable
data class EditorialColors(
    val inkPrimary: Color,
    val inkSecondary: Color,
    val inkMeta: Color,
    val divider: Color,
    val surfaceAlt: Color,
    val accentRed: Color,
    val accentRedContainer: Color,
    val mastheadBorder: Color,
    val marketGain: Color,
    val marketLoss: Color,
    val isDark: Boolean
)

private val LightEditorialColors = EditorialColors(
    inkPrimary = EditorialNavy,
    inkSecondary = EditorialSecondaryTextLight,
    inkMeta = EditorialMetaTextLight,
    divider = EditorialDividerLight,
    surfaceAlt = EditorialSurfaceAltLight,
    accentRed = EditorialRed,
    accentRedContainer = EditorialRedContainerLight,
    mastheadBorder = EditorialNavy,
    marketGain = EditorialGainLight,
    marketLoss = EditorialLossLight,
    isDark = false
)

private val DarkEditorialColors = EditorialColors(
    inkPrimary = EditorialPrimaryDark,
    inkSecondary = EditorialSecondaryTextDark,
    inkMeta = EditorialMetaTextDark,
    divider = EditorialDividerDark,
    surfaceAlt = EditorialSurfaceAltDark,
    accentRed = EditorialRedDark,
    accentRedContainer = EditorialRedContainerDark,
    mastheadBorder = EditorialPrimaryDark,
    marketGain = EditorialGainDark,
    marketLoss = EditorialLossDark,
    isDark = true
)

private val LightColorScheme = lightColorScheme(
    primary = EditorialNavy,
    onPrimary = Color.White,
    primaryContainer = EditorialNavyContainerLight,
    onPrimaryContainer = EditorialNavy,
    secondary = EditorialRed,
    onSecondary = Color.White,
    secondaryContainer = EditorialRedContainerLight,
    onSecondaryContainer = EditorialRed,
    background = EditorialBackgroundLight,
    onBackground = EditorialNavy,
    surface = EditorialSurfaceLight,
    onSurface = EditorialNavy,
    surfaceVariant = EditorialSurfaceAltLight,
    onSurfaceVariant = EditorialSecondaryTextLight,
    outline = EditorialDividerLight,
    outlineVariant = EditorialDividerLight
)

private val DarkColorScheme = darkColorScheme(
    primary = EditorialPrimaryDark,
    onPrimary = EditorialNavy,
    primaryContainer = EditorialNavyContainerDark,
    onPrimaryContainer = EditorialPrimaryDark,
    secondary = EditorialRedDark,
    onSecondary = Color.White,
    secondaryContainer = EditorialRedContainerDark,
    onSecondaryContainer = Color(0xFFFFD9DC),
    background = EditorialBackgroundDark,
    onBackground = EditorialPrimaryDark,
    surface = EditorialSurfaceDark,
    onSurface = EditorialPrimaryDark,
    surfaceVariant = EditorialSurfaceAltDark,
    onSurfaceVariant = EditorialSecondaryTextDark,
    outline = EditorialDividerDark,
    outlineVariant = EditorialDividerDark
)

private val EditorialShapes = Shapes(
    extraSmall = RoundedCornerShape(2.dp),
    small = RoundedCornerShape(4.dp),
    medium = RoundedCornerShape(6.dp),
    large = RoundedCornerShape(8.dp),
    extraLarge = RoundedCornerShape(12.dp)
)

val LocalEditorialColors = staticCompositionLocalOf { LightEditorialColors }

object EditorialTheme {
    val colors: EditorialColors
        @Composable get() = LocalEditorialColors.current
}

@Composable
fun WorldWireTheme(
    darkTheme: Boolean,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val editorialColors = if (darkTheme) DarkEditorialColors else LightEditorialColors

    CompositionLocalProvider(LocalEditorialColors provides editorialColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = EditorialTypography,
            shapes = EditorialShapes,
            content = content
        )
    }
}
