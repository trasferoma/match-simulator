package org.tasktelemetry.matchsimulator.android.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf

private val LocalMatchColors = staticCompositionLocalOf { MatchColors.retro }

private val LocalMatchDimensions = staticCompositionLocalOf { MatchDimensions.standard }

internal val retroColorScheme: ColorScheme = darkColorScheme(
    primary = MatchColors.retro.tileText,
    onPrimary = MatchColors.retro.tileShade,
    secondary = MatchColors.retro.secondary,
    onSecondary = MatchColors.retro.onSecondary,
    secondaryContainer = MatchColors.retro.secondaryContainer,
    onSecondaryContainer = MatchColors.retro.bodyText,
    background = MatchColors.retro.screenBackground,
    onBackground = MatchColors.retro.bodyText,
    surface = MatchColors.retro.screenBackground,
    onSurface = MatchColors.retro.bodyText,
    onSurfaceVariant = MatchColors.retro.mutedText,
    outline = MatchColors.retro.mutedText,
    outlineVariant = MatchColors.retro.mutedText,
    surfaceContainer = MatchColors.retro.overlayBackground,
    surfaceContainerHigh = MatchColors.retro.overlayBackground,
    error = MatchColors.retro.errorText,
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

    val tileShape = RoundedCornerShape(MatchDimensions.standard.tileCornerRadius)
}

@Composable
fun MatchSimulatorTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = retroColorScheme, typography = MatchTypography.retro) {
        CompositionLocalProvider(
            LocalMatchColors provides MatchColors.retro,
            LocalMatchDimensions provides MatchDimensions.standard,
        ) {
            Surface(content = content)
        }
    }
}
