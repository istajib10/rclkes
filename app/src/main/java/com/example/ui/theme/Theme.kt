package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColorScheme = darkColorScheme(
    primary = Teal500,
    secondary = Indigo400,
    tertiary = Amber500,
    background = Slate900, // #0F1115
    surface = Slate850, // #1E2025
    onPrimary = Color.White,
    onSecondary = Color.White,
    onTertiary = Color.White,
    onBackground = Slate300, // #E2E2E6
    onSurface = Slate300, // #E2E2E6
    surfaceVariant = Slate800, // #33353A
    onSurfaceVariant = Slate300, // #E2E2E6
    outline = Slate800 // #33353A
)

private val LightColorScheme = lightColorScheme(
    primary = Teal600,
    secondary = Indigo500,
    tertiary = Amber600,
    background = Slate100,
    surface = Color.White,
    onPrimary = Color.White,
    onSecondary = Color.White,
    onTertiary = Color.White,
    onBackground = Slate900,
    onSurface = Slate900,
    surfaceVariant = Slate200,
    onSurfaceVariant = Slate700,
    outline = Slate400
)

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
