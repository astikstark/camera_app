package com.androidclub.camcraft.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.androidclub.camcraft.data.model.ThemeMode

private val DarkColors = darkColorScheme(
    primary = AndroidGreen,
    onPrimary = Color(0xFF052010),
    secondary = CyberOrange,
    onSecondary = Color(0xFF2B1100),
    tertiary = CyberPurple,
    background = DarkBackground,
    onBackground = Color(0xFFEDF2F7),
    surface = DarkSurface,
    onSurface = Color(0xFFEDF2F7),
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = Color(0xFFB8C4D4)
)

private val LightColors = lightColorScheme(
    primary = AndroidGreenDark,
    onPrimary = Color.White,
    secondary = CyberOrange,
    onSecondary = Color.White,
    tertiary = CyberPurple,
    background = LightBackground,
    onBackground = Color(0xFF12161F),
    surface = LightSurface,
    onSurface = Color(0xFF12161F),
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = Color(0xFF4A5568)
)

@Composable
fun CamCraftTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    content: @Composable () -> Unit
) {
    val useDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
    }

    MaterialTheme(
        colorScheme = if (useDark) DarkColors else LightColors,
        content = content
    )
}
