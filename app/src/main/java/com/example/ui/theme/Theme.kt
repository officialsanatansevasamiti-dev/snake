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

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    DARK("Dark Royal"),
    LIGHT("Light Royal")
}

@Immutable
data class RoyalExtras(
    val isDark: Boolean,
    val gold: Color,
    val goldBright: Color,
    val maroon: Color,
    val purpleGlow: Color,
    val surfaceGlass: Color,
    val surfaceElevated: Color,
    val borderGold: Color,
    val borderSubtle: Color,
    val online: Color,
    val warning: Color,
    val danger: Color,
    val backdropStart: Color,
    val backdropEnd: Color,
    val hudScrim: Color
)

private val DarkRoyalExtras = RoyalExtras(
    isDark = true,
    gold = RoyalGold,
    goldBright = RoyalGoldBright,
    maroon = RoyalMaroon,
    purpleGlow = RoyalPurpleGlow,
    surfaceGlass = Color(0xD81A0C12),
    surfaceElevated = RoyalSurfaceHighDark,
    borderGold = Color(0x99D4AF37),
    borderSubtle = RoyalBorderDark,
    online = RoyalEmeraldOnline,
    warning = RoyalAmberWarn,
    danger = RoyalCrimsonError,
    backdropStart = RoyalObsidian,
    backdropEnd = Color(0xFF240914),
    hudScrim = Color(0xB80E0509)
)

private val LightRoyalExtras = RoyalExtras(
    isDark = false,
    gold = RoyalChampagneGold,
    goldBright = RoyalGold,
    maroon = RoyalSubtleMaroon,
    purpleGlow = RoyalLightPurple,
    surfaceGlass = Color(0xECFFFFFF),
    surfaceElevated = RoyalCream,
    borderGold = Color(0xAAB38B27),
    borderSubtle = RoyalBorderLight,
    online = RoyalEmeraldOnline,
    warning = RoyalAmberWarn,
    danger = RoyalCrimsonError,
    backdropStart = RoyalIvory,
    backdropEnd = RoyalCream,
    hudScrim = Color(0xDFFAF5EC)
)

val LocalRoyalExtras = staticCompositionLocalOf { DarkRoyalExtras }

private val DarkRoyalScheme = darkColorScheme(
    primary = RoyalGold,
    onPrimary = Color(0xFF1F1202),
    primaryContainer = RoyalMaroon,
    onPrimaryContainer = RoyalGoldBright,
    secondary = RoyalPurple,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFF34184E),
    onSecondaryContainer = RoyalPurpleGlow,
    tertiary = RoyalMaroonBright,
    onTertiary = RoyalInkOnDark,
    background = RoyalDeepBlack,
    onBackground = RoyalInkOnDark,
    surface = RoyalSurfaceDark,
    onSurface = RoyalInkOnDark,
    surfaceVariant = RoyalSurfaceHighDark,
    onSurfaceVariant = RoyalInkMutedDark,
    outline = RoyalBorderDark,
    outlineVariant = Color(0xFF3A1C27),
    error = RoyalCrimsonError,
    onError = Color.White
)

private val LightRoyalScheme = lightColorScheme(
    primary = RoyalChampagneGold,
    onPrimary = Color.White,
    primaryContainer = RoyalChampagneLight,
    onPrimaryContainer = RoyalInkOnLight,
    secondary = RoyalSubtleMaroon,
    onSecondary = Color.White,
    secondaryContainer = RoyalMaroonTint,
    onSecondaryContainer = RoyalSubtleMaroon,
    tertiary = RoyalLightPurple,
    onTertiary = Color.White,
    background = RoyalIvory,
    onBackground = RoyalInkOnLight,
    surface = RoyalWhite,
    onSurface = RoyalInkOnLight,
    surfaceVariant = RoyalCream,
    onSurfaceVariant = RoyalInkMutedLight,
    outline = RoyalBorderLight,
    outlineVariant = Color(0xFFE7DAC6),
    error = RoyalCrimsonError,
    onError = Color.White
)

val RoyalShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun DGSnakeRoyaleTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val useDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
    }
    val colors = if (useDark) DarkRoyalScheme else LightRoyalScheme
    val extras = if (useDark) DarkRoyalExtras else LightRoyalExtras

    CompositionLocalProvider(LocalRoyalExtras provides extras) {
        MaterialTheme(
            colorScheme = colors,
            typography = RoyalTypography,
            shapes = RoyalShapes,
            content = content
        )
    }
}

object RoyalTheme {
    val extras: RoyalExtras
        @Composable get() = LocalRoyalExtras.current
}
