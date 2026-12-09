package org.tasktelemetry.matchsimulator.android.match

import java.util.Optional
import org.tasktelemetry.matchsimulator.engine.MatchSide
import org.tasktelemetry.matchsimulator.engine.event.Deployment
import org.tasktelemetry.matchsimulator.engine.event.MatchTime
import org.tasktelemetry.matchsimulator.engine.state.MatchPeriod
import org.tasktelemetry.matchsimulator.engine.state.Score
import org.tasktelemetry.matchsimulator.engine.team.PlayStyle
import org.tasktelemetry.matchsimulator.engine.team.Player
import org.tasktelemetry.matchsimulator.engine.team.PlayerAttributes
import org.tasktelemetry.matchsimulator.engine.team.Role
import org.tasktelemetry.matchsimulator.narration.BallMark
import org.tasktelemetry.matchsimulator.narration.MatchSetups
import org.tasktelemetry.matchsimulator.narration.PitchView
import org.tasktelemetry.matchsimulator.narration.TeamSetup
import org.tasktelemetry.matchsimulator.narration.highlights.LinePause
import org.tasktelemetry.matchsimulator.narration.highlights.NarratedLine
import org.tasktelemetry.matchsimulator.narration.field.FieldPlayer
import org.tasktelemetry.matchsimulator.narration.field.PitchPoint
import org.tasktelemetry.matchsimulator.narration.field.PitchScene
import org.tasktelemetry.matchsimulator.narration.field.PlayerSpot
import org.tasktelemetry.matchsimulator.narration.highlights.NarratedSegment

object ScriptedSegments {

    const val GOAL_TEXT = "Gol!"
    const val CHANCE_TEXT = "Occasione!"

    private val setup = TeamSetup(Deployment(4, 4, 2), PlayStyle.BALANCED)
    private val setups = MatchSetups(setup, setup)

    fun viewAt(column: Int): PitchView {
        val time = MatchTime(MatchPeriod.SECOND_HALF, 0)
        return PitchView(column, BallMark.STOPPED, Score(0, 0), setups, time)
    }

    fun viewWithScore(home: Int, away: Int): PitchView {
        val time = MatchTime(MatchPeriod.SECOND_HALF, 0)
        return PitchView(0, BallMark.STOPPED, Score(home, away), setups, time)
    }

    fun frameAt(column: Int): NarratedSegment = NarratedSegment.Frame("frame $column", viewAt(column))

    fun stopWithAGoal(): NarratedSegment {
        val view = viewAt(PitchView.COLUMN_COUNT - 1)
        val goalLine = NarratedLine(GOAL_TEXT, LinePause.GOAL_LINE, "goal field", view)
        return NarratedSegment.Stop("stop field", view, listOf(goalLine), false)
    }

    fun replayStop(): NarratedSegment {
        val view = viewAt(PitchView.COLUMN_COUNT - 1)
        val chanceLine = NarratedLine(CHANCE_TEXT, LinePause.CHANCE_LINE, "chance field", view)
        val openingScene = sceneWithBallAt(0.5)
        val sceneAfterTheChance = sceneWithBallAt(0.8)
        val movement = NarratedSegment.ReplayMovement.PACED
        val step = NarratedSegment.ReplayStep(sceneAfterTheChance, movement, listOf(chanceLine))
        return NarratedSegment.ReplayStop("replay field", view, emptyList(), openingScene, listOf(step), emptyList())
    }

    fun sceneWithBallAt(ballY: Double): PitchScene {
        val homeKeeper = keeper("home keeper", MatchSide.HOME)
        val awayKeeper = keeper("away keeper", MatchSide.AWAY)
        val spots = listOf(
            PlayerSpot(homeKeeper, PitchPoint(0.5, 0.05)),
            PlayerSpot(awayKeeper, PitchPoint(0.5, 0.95)),
        )
        return PitchScene(spots, PitchPoint(0.5, ballY), Optional.empty())
    }

    private fun keeper(name: String, side: MatchSide): FieldPlayer {
        val attributes = PlayerAttributes(50, 50, 50, 50, 50, 50, 50, 50, 50)
        return FieldPlayer(Player(name, Role.GOALKEEPER, Player.DEFAULT_AGE, attributes), side)
    }
}
