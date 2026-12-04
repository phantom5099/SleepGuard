package com.sleepguard.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val NightColorScheme = darkColorScheme(
    primary = Color(0xFFFFD166),
    onPrimary = Color(0xFF1A1400),
    primaryContainer = Color(0xFF3A2E0B),
    onPrimaryContainer = Color(0xFFFFE6A3),
    secondary = Color(0xFF7DD3FC),
    onSecondary = Color(0xFF082F49),
    background = Color(0xFF0F1324),
    onBackground = Color(0xFFE2E8F0),
    surface = Color(0xFF161B33),
    onSurface = Color(0xFFE2E8F0),
    surfaceVariant = Color(0xFF1E2642),
    onSurfaceVariant = Color(0xFF94A3B8),
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A)
)

@Composable
fun SleepGuardTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = NightColorScheme,
        content = content
    )
}
