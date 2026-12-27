package org.tasktelemetry.matchsimulator.android.league

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.tasktelemetry.matchsimulator.league.past.PastProgress

class GenerationCountersPlanTest {

    @Test
    fun theCompletedFractionCountsTheFinishedSeasonsAndThePlayedRoundsOfTheCurrentOne() {
        assertThat(completedFraction(null)).isEqualTo(0f)
        assertThat(completedFraction(PastProgress(2, 2, 17, 34))).isEqualTo(0.75f)
        assertThat(completedFraction(PastProgress(2, 2, 34, 34))).isEqualTo(1f)
    }

    @Test
    fun aCounterShowsTheShareOfItsFinalValueAlreadyReached() {
        assertThat(countedValue(80, 0f)).isEqualTo(0)
        assertThat(countedValue(80, 0.5f)).isEqualTo(40)
        assertThat(countedValue(80, 1f)).isEqualTo(80)
    }
}
