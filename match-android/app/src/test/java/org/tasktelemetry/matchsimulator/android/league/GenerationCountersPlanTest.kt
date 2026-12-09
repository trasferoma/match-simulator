package org.tasktelemetry.matchsimulator.android.league

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

class GenerationCountersPlanTest {

    private val plan = GenerationCountersPlan.decorative()

    @Test
    fun thePlanHasOneRowPerSeriesAndOneCounterPerColumn() {
        assertThat(plan.rows).hasSize(GenerationCountersPlan.SERIES)
        assertThat(plan.rows).allMatch { row -> row.size == GenerationCountersPlan.COLUMNS }
        assertThat(plan.rows.flatten()).hasSize(GenerationCountersPlan.SERIES * GenerationCountersPlan.COLUMNS)
    }

    @Test
    fun everyFinalValueIsBetweenFortyFiveAndNinetyNine() {
        val finalValues = plan.rows.flatten().map { counter -> counter.finalValue }

        assertThat(finalValues).allMatch { value -> value in 45..99 }
    }

    @Test
    fun everyDurationIsBetweenTwelveHundredAndTwentyFiveHundredMilliseconds() {
        val durations = plan.rows.flatten().map { counter -> counter.durationMillis }

        assertThat(durations).allMatch { duration -> duration in 1_200..2_500 }
    }

    @Test
    fun theLongestDurationIsTheSlowestCounterAndStaysWithinTheLimit() {
        val slowest = plan.rows.flatten().maxOf { counter -> counter.durationMillis }

        assertThat(plan.longestDurationMillis).isEqualTo(slowest)
        assertThat(plan.longestDurationMillis).isLessThanOrEqualTo(2_500)
    }

    @Test
    fun theSameSeedGivesTheSamePlan() {
        val again = GenerationCountersPlan.decorative()

        assertThat(again.rows).isEqualTo(plan.rows)
    }

    @Test
    fun aDifferentSeedGivesADifferentPlan() {
        val other = GenerationCountersPlan.decorative(seed = 7L)

        assertThat(other.rows).isNotEqualTo(plan.rows)
    }

    @Test
    fun theCountersHaveDifferentSpeeds() {
        val durations = plan.rows.flatten().map { counter -> counter.durationMillis }

        assertThat(durations.toSet().size).isGreaterThan(1)
    }
}
