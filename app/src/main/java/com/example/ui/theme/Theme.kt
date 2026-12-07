package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val LouisTvDarkColorScheme =
  darkColorScheme(
    primary = AccentBlue,
    onPrimary = NavyDeepest,
    secondary = FocusGlowIce,
    onSecondary = NavyDeepest,
    background = NavyDeepest,
    onBackground = TextPrimary,
    surface = PanelSurface,
    onSurface = TextPrimary,
    surfaceVariant = NavySurface,
    onSurfaceVariant = TextSecondary,
    outline = PanelBorder,
  )

@Composable
fun LouisTvTheme(content: @Composable () -> Unit) {
  MaterialTheme(colorScheme = LouisTvDarkColorScheme, typography = Typography, content = content)
}
