package com.mirabelle.app.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val MirabelleLightColors =
    lightColorScheme(
        primary = Accent,
        onPrimary = CardBackground,
        primaryContainer = AccentLight,
        onPrimaryContainer = AccentDark,
        secondary = InkSecondary,
        onSecondary = CardBackground,
        background = Background,
        onBackground = InkPrimary,
        surface = CardBackground,
        onSurface = InkPrimary,
        surfaceVariant = CreamBackground,
        onSurfaceVariant = InkSecondary,
        outline = BorderRule,
        error = WineRed,
        onError = CardBackground,
    )

@Composable
fun MirabelleTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = MirabelleLightColors,
        typography = mirabelleTypography(),
        shapes = MaterialTheme.shapes, // default M3 shapes; override in Phase 5
        content = content,
    )
}
