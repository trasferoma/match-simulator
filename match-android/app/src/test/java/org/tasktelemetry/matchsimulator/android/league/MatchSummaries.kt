package org.tasktelemetry.matchsimulator.android.league

import org.tasktelemetry.matchsimulator.engine.MatchSide
import org.tasktelemetry.matchsimulator.engine.event.MatchTime
import org.tasktelemetry.matchsimulator.engine.state.MatchPeriod
import org.tasktelemetry.matchsimulator.engine.state.Score
import org.tasktelemetry.matchsimulator.summary.ContourCounters
import org.tasktelemetry.matchsimulator.summary.MatchIncident
import org.tasktelemetry.matchsimulator.summary.MatchSummary
import org.tasktelemetry.matchsimulator.summary.Suspension
import org.tasktelemetry.matchsimulator.summary.TeamStatistics

internal fun summaryOf(score: Score): MatchSummary {
    val statistics = TeamStatistics(0, 0, 0.0, 0, ContourCounters.none())
    val time = MatchTime(MatchPeriod.SECOND_HALF, 0)
    val suspension = Suspension(MatchSide.HOME, score, time)
    return MatchSummary(emptyList(), statistics, statistics, suspension)
}

internal fun summaryWith(incidents: List<MatchIncident>): MatchSummary {
    val statistics = TeamStatistics(0, 0, 0.0, 0, ContourCounters.none())
    return MatchSummary(emptyList(), statistics, statistics, null, incidents)
}
