package org.tasktelemetry.matchsimulator.android.match

import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.within
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource

class BallScaleTest {

    @ParameterizedTest
    @CsvSource("0, 1", "1.8, 1", "3, 1.4", "4.2, 1.8", "20, 1.8")
    fun theBallGrowsOnlyAboveTheHeadsAndNeverBeyondTheLargestSize(heightMeters: Float, expected: Float) {
        assertThat(BallScale.of(heightMeters)).isCloseTo(expected, within(0.001f))
    }
}
