package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val PhotoshopDarkColorScheme = darkColorScheme(
    primary = PsTheme.accent,
    onPrimary = Color.White,
    primaryContainer = PsTheme.selectionBg,
    onPrimaryContainer = PsTheme.accent,
    secondary = PsTheme.accentHover,
    onSecondary = Color.White,
    background = PsTheme.barBg,
    onBackground = PsTheme.text,
    surface = PsTheme.panelBg,
    onSurface = PsTheme.text,
    surfaceVariant = PsTheme.surfaceHighlight,
    onSurfaceVariant = PsTheme.textSecondary,
    outline = PsTheme.border,
    error = PsTheme.error,
    onError = Color.White
)

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = true,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = PhotoshopDarkColorScheme,
        typography = Typography,
        content = content
    )
}
