package com.aqzey.marktive.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.aqzey.marktive.data.model.ThemeMode

private val LightColors = lightColorScheme(
    primary = ElectricBlue,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDBEAFE),
    onPrimaryContainer = Navy,
    secondary = Navy,
    onSecondary = Color.White,
    secondaryContainer = LightSurfaceVariant,
    onSecondaryContainer = Navy,
    tertiary = AmberAccent,
    onTertiary = Navy,
    background = LightBackground,
    onBackground = Navy,
    surface = LightSurface,
    onSurface = Navy,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = SlateText,
    outline = Color(0xFF94A3B8),
    error = ErrorRed,
    onError = Color.White
)

private val DarkColors = darkColorScheme(
    primary = ElectricBlueLight,
    onPrimary = Navy,
    primaryContainer = ElectricBlueDark,
    onPrimaryContainer = Color.White,
    secondary = SlateTextDark,
    onSecondary = Navy,
    secondaryContainer = NavySurface,
    onSecondaryContainer = Color.White,
    tertiary = AmberAccent,
    onTertiary = Navy,
    background = Navy,
    onBackground = Color.White,
    surface = NavySurface,
    onSurface = Color.White,
    surfaceVariant = NavyBorder,
    onSurfaceVariant = SlateTextDark,
    outline = Color(0xFF64748B),
    error = ErrorRedLight,
    onError = Navy
)

@Composable
fun MarktiveTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val useDark = when (themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    MaterialTheme(
        colorScheme = if (useDark) DarkColors else LightColors,
        typography = MarktiveTypography,
        content = content
    )
}
