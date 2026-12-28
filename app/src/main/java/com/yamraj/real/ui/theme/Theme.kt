package com.yamraj.real.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val OledBlack = Color(0xFF000000)
val DarkSurface = Color(0xFF0D1117)
val AccentBlue = Color(0xFF2563EB)
val TextPrimary = Color(0xFFE6EDF3)
val TextMuted = Color(0xFF8B949E)

private val YamrajColorScheme = darkColorScheme(
    primary = AccentBlue,
    background = OledBlack,
    surface = DarkSurface,
    onPrimary = Color.White,
    onBackground = TextPrimary,
    onSurface = TextPrimary,
    onSurfaceVariant = TextMuted
)

@Composable
fun YamrajRealTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = YamrajColorScheme,
        content = content
    )
}
