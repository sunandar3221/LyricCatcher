package com.lyriccatcher.app.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColors = darkColorScheme(
    primary = Color(0xFF9D8CFF),
    onPrimary = Color(0xFF1E1348),
    primaryContainer = Color(0xFF352870),
    onPrimaryContainer = Color(0xFFE7E0FF),
    secondary = Color(0xFF5CE1E6),
    onSecondary = Color(0xFF003739),
    background = Color(0xFF0F1016),
    onBackground = Color(0xFFECECF4),
    surface = Color(0xFF171923),
    onSurface = Color(0xFFECECF4),
    surfaceVariant = Color(0xFF232635),
    onSurfaceVariant = Color(0xFFC2C4D6),
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF5B42F3),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFE7E0FF),
    onPrimaryContainer = Color(0xFF1B0B6E),
    secondary = Color(0xFF007A82),
    onSecondary = Color(0xFFFFFFFF),
    background = Color(0xFFF7F7FB),
    onBackground = Color(0xFF171821),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF171821),
    surfaceVariant = Color(0xFFEBECF5),
    onSurfaceVariant = Color(0xFF474A5E),
)

@Composable
fun LyricCatcherTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        content = content,
    )
}
