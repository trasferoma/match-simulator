package org.tasktelemetry.matchsimulator.android.match

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource
import org.tasktelemetry.matchsimulator.engine.MatchSide
import org.tasktelemetry.matchsimulator.summary.ContourCounters
import org.tasktelemetry.matchsimulator.summary.MatchSummary
import org.tasktelemetry.matchsimulator.summary.TeamStatistics

class AnalysisOfferTest {

    @ParameterizedTest
    @EnumSource(MatchSide::class)
    fun theAnalysisIsOfferedForAFinishedMatchWithAnAnalysisAndAGuidedTeam(side: MatchSide) {
        assertThat(offersAnalysis(analysedSummary(), side)).isTrue()
    }

    @Test
    fun theAnalysisIsNotOfferedWithoutAGuidedTeam() {
        assertThat(offersAnalysis(analysedSummary(), null)).isFalse()
    }

    @Test
    fun theAnalysisIsNotOfferedForASuspendedMatch() {
        assertThat(offersAnalysis(analysedSummary(suspended = true), MatchSide.HOME)).isFalse()
    }

    @Test
    fun theAnalysisIsNotOfferedWhenTheSummaryHasNone() {
        val statistics = TeamStatistics(0, 0, 0.0, 0, ContourCounters.none())
        val withoutAnalysis = MatchSummary(emptyList(), statistics, statistics)

        assertThat(offersAnalysis(withoutAnalysis, MatchSide.HOME)).isFalse()
    }
}
