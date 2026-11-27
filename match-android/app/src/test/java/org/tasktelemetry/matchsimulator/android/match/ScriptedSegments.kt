package org.tasktelemetry.matchsimulator.android.match

import org.tasktelemetry.matchsimulator.engine.event.Deployment
import org.tasktelemetry.matchsimulator.engine.event.MatchTime
import org.tasktelemetry.matchsimulator.engine.state.MatchPeriod
import org.tasktelemetry.matchsimulator.engine.state.Score
import org.tasktelemetry.matchsimulator.engine.team.PlayStyle
import org.tasktelemetry.matchsimulator.narration.BallMark
import org.tasktelemetry.matchsimulator.narration.MatchSetups
import org.tasktelemetry.matchsimulator.narration.PitchView
import org.tasktelemetry.matchsimulator.narration.TeamSetup
import org.tasktelemetry.matchsimulator.narration.highlights.LinePause
import org.tasktelemetry.matchsimulator.narration.highlights.NarratedLine
import org.tasktelemetry.matchsimulator.narration.highlights.NarratedSegment

object ScriptedSegments {

    const val GOAL_TEXT = "Gol!"

    private val setup = TeamSetup(Deployment(4, 4, 2), PlayStyle.BALANCED)
    private val setups = MatchSetups(setup, setup)

    fun viewAt(column: Int): PitchView {
        val time = MatchTime(MatchPeriod.SECOND_HALF, 0)
        return PitchView(column, BallMark.STOPPED, Score(0, 0), setups, time)
    }

    fun frameAt(column: Int): NarratedSegment = NarratedSegment.Frame("frame $column", viewAt(column))

    fun stopWithAGoal(): NarratedSegment {
        val view = viewAt(PitchView.COLUMN_COUNT - 1)
        val goalLine = NarratedLine(GOAL_TEXT, LinePause.GOAL_LINE, "goal field", view)
        return NarratedSegment.Stop("stop field", view, listOf(goalLine), false)
    }
}
