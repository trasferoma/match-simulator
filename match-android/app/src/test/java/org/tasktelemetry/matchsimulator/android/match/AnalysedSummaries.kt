package org.tasktelemetry.matchsimulator.android.match

import org.tasktelemetry.matchsimulator.engine.MatchSide
import org.tasktelemetry.matchsimulator.engine.event.Deployment
import org.tasktelemetry.matchsimulator.engine.event.MatchTime
import org.tasktelemetry.matchsimulator.engine.state.MatchPeriod
import org.tasktelemetry.matchsimulator.engine.state.Score
import org.tasktelemetry.matchsimulator.engine.team.PlayStyle
import org.tasktelemetry.matchsimulator.summary.ContourCounters
import org.tasktelemetry.matchsimulator.summary.MatchSummary
import org.tasktelemetry.matchsimulator.summary.Suspension
import org.tasktelemetry.matchsimulator.summary.TeamStatistics
import org.tasktelemetry.matchsimulator.summary.analysis.BaseFigures
import org.tasktelemetry.matchsimulator.summary.analysis.FieldSetup
import org.tasktelemetry.matchsimulator.summary.analysis.MatchAnalysis
import org.tasktelemetry.matchsimulator.summary.analysis.MatchVerdict
import org.tasktelemetry.matchsimulator.summary.analysis.SideAnalysis
import org.tasktelemetry.matchsimulator.summary.analysis.SideLineup

internal fun anAnalysis(): MatchAnalysis {
    val home = SideAnalysis(MatchVerdict.WIN, emptyList())
    val away = SideAnalysis(MatchVerdict.LOSS, emptyList())
    val baseFigures = BaseFigures(12, 7, 1.35, 0.80, 0.55)
    val setup = FieldSetup(Deployment(4, 4, 2), PlayStyle.BALANCED)
    val lineup = SideLineup(setup, setup)
    return MatchAnalysis(Score(1, 0), false, home, away, baseFigures, lineup, lineup)
}

internal fun analysedSummary(suspended: Boolean = false): MatchSummary {
    val statistics = TeamStatistics(0, 0, 0.0, 0, ContourCounters.none())
    val suspension = if (suspended) suspensionOf() else null
    val summary = MatchSummary(emptyList(), statistics, statistics, suspension)
    return summary.withAnalysis(anAnalysis())
}

private fun suspensionOf(): Suspension {
    val time = MatchTime(MatchPeriod.SECOND_HALF, 0)
    return Suspension(MatchSide.HOME, Score(3, 0), time)
}
