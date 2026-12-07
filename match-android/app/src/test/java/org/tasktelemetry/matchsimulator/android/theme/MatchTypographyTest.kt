package org.tasktelemetry.matchsimulator.android.theme

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

class MatchTypographyTest {

    private val typography = MatchTypography.retro
    private val pixelFont = MatchTypography.pixelFontFamily

    @Test
    fun displayAndHeadlineStylesUseThePixelFont() {
        val styles = listOf(
            typography.displayLarge, typography.displayMedium, typography.displaySmall,
            typography.headlineLarge, typography.headlineMedium, typography.headlineSmall,
        )

        assertThat(styles.map { it.fontFamily }).containsOnly(pixelFont)
    }

    @Test
    fun titleBodyAndLabelStylesDoNotUseThePixelFont() {
        val styles = listOf(
            typography.titleLarge, typography.titleMedium, typography.titleSmall,
            typography.bodyLarge, typography.bodyMedium, typography.bodySmall,
            typography.labelLarge, typography.labelMedium, typography.labelSmall,
        )

        assertThat(styles.map { it.fontFamily }).doesNotContain(pixelFont)
    }
}
