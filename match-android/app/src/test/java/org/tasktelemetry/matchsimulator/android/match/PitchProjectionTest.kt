package org.tasktelemetry.matchsimulator.android.match

import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.within
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource

class PitchProjectionTest {

    private val projection = PitchProjection(width = 680f, height = 1120f)

    @ParameterizedTest
    @CsvSource("0, 68, 0, 1085", "105, 0, 680, 35", "52.5, 34, 340, 560", "106, 34, 340, 25")
    fun aPointOfThePitchIsTouchedWhereItIsDrawnBehindTheMarginOfTheGoalLines(
        along: Float,
        across: Float,
        x: Float,
        y: Float,
    ) {
        assertThat(projection.pixelX(across)).isCloseTo(x, within(0.01f))
        assertThat(projection.pixelY(along)).isCloseTo(y, within(0.01f))
        assertThat(projection.acrossAt(x)).isCloseTo(across, within(0.01f))
        assertThat(projection.alongAt(y)).isCloseTo(along, within(0.01f))
    }
}
