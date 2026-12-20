package com.qalstudio.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val DarkColors = darkColorScheme(
    primary = QalGoldLight,
    onPrimary = QalNavy,
    secondary = QalGold,
    background = QalNavy,
    surface = QalNavyLight,
    onBackground = QalCream,
    onSurface = QalCream
)

private val LightColors = lightColorScheme(
    primary = QalNavy,
    onPrimary = QalCream,
    secondary = QalGold,
    background = QalCream,
    surface = androidx.compose.ui.graphics.Color.White,
    onBackground = QalInk,
    onSurface = QalInk
)

@Composable
fun QalTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = MaterialTheme.typography,
        content = content
    )
}
