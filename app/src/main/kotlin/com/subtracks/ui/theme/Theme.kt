package com.subtracks.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColors =
    lightColorScheme(
        primary = Color(0xFFD6390F),
        onPrimary = Color.White,
        primaryContainer = Color(0xFFFFDBD1),
        onPrimaryContainer = Color(0xFF3A0A00),
        secondaryContainer = Color(0xFFEDEDF0),
        onSecondaryContainer = Color(0xFF1C1C1E),
        background = Color.White,
        onBackground = Color(0xFF000000),
        surface = Color.White,
        onSurface = Color(0xFF000000),
        surfaceVariant = Color(0xFFEDEDF0),
        onSurfaceVariant = Color(0xFF6C6C70),
        surfaceContainerLowest = Color.White,
        surfaceContainerLow = Color(0xFFF7F7F9),
        surfaceContainer = Color(0xFFF2F2F7),
        surfaceContainerHigh = Color(0xFFEFEFF4),
        surfaceContainerHighest = Color(0xFFE5E5EA),
        outlineVariant = Color(0xFFD1D1D6),
    )

private val DarkColors =
    darkColorScheme(
        primary = Color(0xFFFF5A36),
        onPrimary = Color.White,
        secondaryContainer = Color(0xFF2C2C2E),
        onSecondaryContainer = Color.White,
        background = Color.Black,
        onBackground = Color.White,
        surface = Color.Black,
        onSurface = Color.White,
        surfaceVariant = Color(0xFF2C2C2E),
        onSurfaceVariant = Color(0xFF98989F),
        surfaceContainerLowest = Color.Black,
        surfaceContainerLow = Color(0xFF111113),
        surfaceContainer = Color(0xFF1C1C1E),
        surfaceContainerHigh = Color(0xFF232325),
        surfaceContainerHighest = Color(0xFF2C2C2E),
        outlineVariant = Color(0xFF38383A),
    )

@Composable
fun SubtracksTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors,
        typography = SubtracksTypography,
        content = content,
    )
}
