package org.tasktelemetry.matchsimulator.android.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

private val LocalMatchColors = staticCompositionLocalOf { MatchColors.light }

private val LocalMatchDimensions = staticCompositionLocalOf { MatchDimensions.standard }

private val colorScheme = lightColorScheme(
    primary = Color(0xFF2F7D4A),
    onPrimary = Color.White,
    secondaryContainer = Color(0xFFE6EBE3),
    onSecondaryContainer = Color(0xFF1D2320),
    background = Color(0xFFFBFBF8),
    surface = Color(0xFFFBFBF8),
    error = Color(0xFFA3261B),
)

object MatchTheme {

    val colors: MatchColors
        @Composable
        @ReadOnlyComposable
        get() = LocalMatchColors.current

    val dimensions: MatchDimensions
        @Composable
        @ReadOnlyComposable
        get() = LocalMatchDimensions.current
}

@Composable
fun MatchSimulatorTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = colorScheme) {
        CompositionLocalProvider(
            LocalMatchColors provides MatchColors.light,
            LocalMatchDimensions provides MatchDimensions.standard,
        ) {
            Surface(content = content)
        }
    }
}
