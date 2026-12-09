package org.tasktelemetry.matchsimulator.android.theme

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

class RetroTextTest {

    @Test
    fun digitRangesCoverOnlyTheDigitRuns() {
        val ranges = digitRanges("5-3-2 D 4/4")

        assertThat(ranges).containsExactly(0..0, 2..2, 4..4, 8..8, 10..10)
    }

    @Test
    fun digitRangesJoinConsecutiveDigits() {
        assertThat(digitRanges("Giornata 12")).containsExactly(9..10)
    }

    @Test
    fun textWithoutDigitsHasNoStyledSpans() {
        val text = withLegibleDigits("Formazione")

        assertThat(text.spanStyles).isEmpty()
    }

    @Test
    fun emptyTextHasNoDigitRanges() {
        assertThat(digitRanges("")).isEmpty()
    }

    @Test
    fun digitsOutsideAsciiAreLeftToThePixelFont() {
        assertThat(digitRanges("٣ ３ 7")).containsExactly(4..4)
    }

    @Test
    fun legibleDigitsKeepTheTextUnchanged() {
        val text = withLegibleDigits("4-5-1")

        assertThat(text.text).isEqualTo("4-5-1")
        assertThat(text.spanStyles).hasSize(3)
    }
}
