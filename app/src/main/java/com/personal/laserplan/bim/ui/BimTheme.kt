package com.personal.laserplan.bim.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/** Tema claro con azul técnico: el mismo color marca botones activos y la selección del plano. */
private val BimColors = lightColorScheme(
    primary = Color(0xFF1456B8),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD7E3FF),
    onPrimaryContainer = Color(0xFF001B3F),
    secondary = Color(0xFF47617F),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD3E4FA),
    onSecondaryContainer = Color(0xFF0B1D33),
    tertiary = Color(0xFF8A5100),
    background = Color(0xFFFAFBFD),
    surface = Color(0xFFFAFBFD),
    surfaceVariant = Color(0xFFDFE3EB),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF4F6FA),
    surfaceContainer = Color(0xFFEEF1F6),
    surfaceContainerHigh = Color(0xFFE8ECF2),
    surfaceContainerHighest = Color(0xFFE2E6ED),
    surfaceTint = Color(0xFF1456B8)
)

/** Envoltorio de Material 3 de toda la app. */
@Composable
fun BimTheme(content: @Composable () -> Unit) = MaterialTheme(colorScheme = BimColors, content = content)
