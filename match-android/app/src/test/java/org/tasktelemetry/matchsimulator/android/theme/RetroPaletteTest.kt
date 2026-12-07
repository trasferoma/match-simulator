package org.tasktelemetry.matchsimulator.android.theme

import androidx.compose.ui.graphics.Color
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.DynamicTest
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestFactory
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

class RetroPaletteTest {

    private val colors = MatchColors.retro
    private val scheme = retroColorScheme
    private val minimumContrast = 4.5

    private data class ColorPair(val name: String, val foreground: Color, val background: Color)

    @TestFactory
    fun tilesAreReadable(): List<DynamicTest> = readable(
        ColorPair("tileText on tile", colors.tileText, colors.tile),
        ColorPair("tileDisabledText on tileDisabled", colors.tileDisabledText, colors.tileDisabled),
        ColorPair("bodyText on tile", colors.bodyText, colors.tile),
    )

    @TestFactory
    fun boardsAndTabsAreReadable(): List<DynamicTest> = readable(
        ColorPair("dimTileText on dimTile", colors.dimTileText, colors.dimTile),
        ColorPair("boardText on board", colors.boardText, colors.board),
        ColorPair("tileText on board", colors.tileText, colors.board),
        ColorPair("mutedText on board", colors.mutedText, colors.board),
        ColorPair("userRowText on userRowBackground", colors.userRowText, colors.userRowBackground),
    )

    @TestFactory
    fun textIsReadableOnTheScreenAndOnTheMatchBackgrounds(): List<DynamicTest> = readable(
        ColorPair("bodyText on screenBackground", colors.bodyText, colors.screenBackground),
        ColorPair("mutedText on screenBackground", colors.mutedText, colors.screenBackground),
        ColorPair("error on screenBackground", scheme.error, colors.screenBackground),
        ColorPair("bodyText on lastLineBackground", colors.bodyText, colors.lastLineBackground),
        ColorPair("bodyText on selectedRowBackground", colors.bodyText, colors.selectedRowBackground),
        ColorPair("bodyText on suspensionBackground", colors.bodyText, colors.suspensionBackground),
        ColorPair("bodyText on refusedReplyBackground", colors.bodyText, colors.refusedReplyBackground),
    )

    @TestFactory
    fun materialControlsAreReadable(): List<DynamicTest> = readable(
        ColorPair("primary on screenBackground", scheme.primary, colors.screenBackground),
        ColorPair("primary on surfaceContainerHigh", scheme.primary, scheme.surfaceContainerHigh),
        ColorPair("onSurface on surface", scheme.onSurface, scheme.surface),
        ColorPair("onSurface on surfaceContainerHigh", scheme.onSurface, scheme.surfaceContainerHigh),
        ColorPair("onSurfaceVariant on surface", scheme.onSurfaceVariant, scheme.surface),
        ColorPair("onSurfaceVariant on surfaceContainerHigh", scheme.onSurfaceVariant, scheme.surfaceContainerHigh),
        ColorPair("onPrimary on primary", scheme.onPrimary, scheme.primary),
        ColorPair("secondary on screenBackground", scheme.secondary, colors.screenBackground),
        ColorPair("outline on screenBackground", scheme.outline, colors.screenBackground),
        ColorPair("onSecondaryContainer on secondaryContainer", scheme.onSecondaryContainer, scheme.secondaryContainer),
    )

    @TestFactory
    fun existingScreensKeepTheirContrast(): List<DynamicTest> = readable(
        ColorPair("mutedText on suspensionBackground", colors.mutedText, colors.suspensionBackground),
        ColorPair("error on refusedReplyBackground", scheme.error, colors.refusedReplyBackground),
        ColorPair("error on selectedRowBackground", scheme.error, colors.selectedRowBackground),
        ColorPair("error on lastLineBackground", scheme.error, colors.lastLineBackground),
        ColorPair("error on suspensionBackground", scheme.error, colors.suspensionBackground),
        ColorPair("invalidTeamText on screenBackground", colors.invalidTeamText, colors.screenBackground),
        ColorPair("invalidTeamText on surfaceContainer", colors.invalidTeamText, scheme.surfaceContainer),
    )

    @Test
    fun noMaterialRoleIsTheTileBlue() {
        val roles = listOf(
            scheme.primary, scheme.onPrimary, scheme.primaryContainer, scheme.onPrimaryContainer,
            scheme.inversePrimary, scheme.secondary, scheme.onSecondary, scheme.secondaryContainer,
            scheme.onSecondaryContainer, scheme.tertiary, scheme.onTertiary, scheme.tertiaryContainer,
            scheme.onTertiaryContainer, scheme.background, scheme.onBackground, scheme.surface,
            scheme.onSurface, scheme.surfaceVariant, scheme.onSurfaceVariant, scheme.surfaceTint,
            scheme.inverseSurface, scheme.inverseOnSurface, scheme.error, scheme.onError,
            scheme.errorContainer, scheme.onErrorContainer, scheme.outline, scheme.outlineVariant,
            scheme.scrim, scheme.surfaceBright, scheme.surfaceDim, scheme.surfaceContainerLowest,
            scheme.surfaceContainerLow, scheme.surfaceContainer, scheme.surfaceContainerHigh,
            scheme.surfaceContainerHighest,
        )

        assertThat(roles).doesNotContain(colors.tile)
    }

    @Test
    fun theScreenBackgroundIsBlack() {
        assertThat(colors.screenBackground).isEqualTo(Color.Black)
        assertThat(scheme.background).isEqualTo(Color.Black)
        assertThat(scheme.surface).isEqualTo(Color.Black)
    }

    private fun readable(vararg pairs: ColorPair): List<DynamicTest> =
        pairs.map { pair -> DynamicTest.dynamicTest(pair.name) { assertReadable(pair) } }

    private fun assertReadable(pair: ColorPair) {
        val contrast = contrastBetween(pair.foreground, pair.background)
        assertThat(contrast).describedAs(pair.name).isGreaterThanOrEqualTo(minimumContrast)
    }

    private fun contrastBetween(first: Color, second: Color): Double {
        val firstLuminance = luminanceOf(first)
        val secondLuminance = luminanceOf(second)
        val lighter = max(firstLuminance, secondLuminance)
        val darker = min(firstLuminance, secondLuminance)
        return (lighter + 0.05) / (darker + 0.05)
    }

    private fun luminanceOf(color: Color): Double {
        val red = linearChannel(color.red)
        val green = linearChannel(color.green)
        val blue = linearChannel(color.blue)
        return 0.2126 * red + 0.7152 * green + 0.0722 * blue
    }

    private fun linearChannel(channel: Float): Double {
        val value = channel.toDouble()
        if (value <= 0.03928) {
            return value / 12.92
        }
        return ((value + 0.055) / 1.055).pow(2.4)
    }
}
