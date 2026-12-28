package com.subtracks.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Values taken from Minidisc's asset catalog (accent, backgroundPrimary/Secondary/Tertiary, text*).
private val LightColors =
    lightColorScheme(
        primary = Color(0xFFE8420E),
        onPrimary = Color.White,
        primaryContainer = Color(0xFFFFE9E2),
        onPrimaryContainer = Color(0xFF3A0A00),
        secondaryContainer = Color(0xFFEFEBE8),
        onSecondaryContainer = Color(0xFF1A1614),
        background = Color(0xFFFBFAF9),
        onBackground = Color(0xFF1A1614),
        surface = Color(0xFFFBFAF9),
        onSurface = Color(0xFF1A1614),
        surfaceVariant = Color(0xFFEFEBE8),
        onSurfaceVariant = Color(0xFF706B67),
        outline = Color(0xFF9C948F),
        surfaceContainerLowest = Color.White,
        surfaceContainerLow = Color(0xFFF5F3F1),
        surfaceContainer = Color.White,
        surfaceContainerHigh = Color(0xFFF5F3F1),
        surfaceContainerHighest = Color(0xFFEAE6E3),
        outlineVariant = Color(0x1FE8420E),
    )

private val DarkColors =
    darkColorScheme(
        primary = Color(0xFFFF6242),
        onPrimary = Color.White,
        primaryContainer = Color(0xFF38221E),
        onPrimaryContainer = Color(0xFFFFDBD1),
        secondaryContainer = Color(0xFF2E2724),
        onSecondaryContainer = Color(0xFFF5F1EF),
        background = Color(0xFF0F0D0C),
        onBackground = Color(0xFFF5F1EF),
        surface = Color(0xFF0F0D0C),
        onSurface = Color(0xFFF5F1EF),
        surfaceVariant = Color(0xFF2A2320),
        onSurfaceVariant = Color(0xFFA8A09B),
        outline = Color(0xFF6E6560),
        surfaceContainerLowest = Color(0xFF0F0D0C),
        surfaceContainerLow = Color(0xFF1A1614),
        surfaceContainer = Color(0xFF231D1A),
        surfaceContainerHigh = Color(0xFF231D1A),
        surfaceContainerHighest = Color(0xFF2E2724),
        outlineVariant = Color(0x26FF6242),
    )

@Composable
fun SubtracksTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors,
        typography = SubtracksTypography,
        content = content,
    )
}
