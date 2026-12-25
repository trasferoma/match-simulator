package org.tasktelemetry.matchsimulator.android.match

import java.util.Optional
import org.tasktelemetry.matchsimulator.engine.MatchSide
import org.tasktelemetry.matchsimulator.engine.motion.BallSpot
import org.tasktelemetry.matchsimulator.engine.motion.MotionFrame
import org.tasktelemetry.matchsimulator.engine.motion.PlayerSpot
import org.tasktelemetry.matchsimulator.engine.state.MatchPeriod
import org.tasktelemetry.matchsimulator.engine.team.Player
import org.tasktelemetry.matchsimulator.engine.team.PlayerAttributes
import org.tasktelemetry.matchsimulator.engine.team.Role

object ScriptedFrames {

    val anna = player("Anna")
    val bruno = player("Bruno")
    val carla = player("Carla")

    fun at(
        seconds: Double,
        spots: List<PlayerSpot> = emptyList(),
        ballAlong: Double = 0.0,
        period: MatchPeriod = MatchPeriod.FIRST_HALF,
        stopped: Boolean = false,
    ): MotionFrame {
        val ball = BallSpot(ballAlong, 34.0, 0.0, Optional.empty())
        return MotionFrame(period, seconds, MatchSide.HOME, stopped, spots, ball)
    }

    fun spot(player: Player, along: Double, across: Double): PlayerSpot =
        PlayerSpot(player, MatchSide.HOME, along, across)

    private fun player(name: String): Player {
        val attributes = PlayerAttributes(50, 50, 50, 50, 50, 50, 50, 50, 50)
        return Player(name, Role.MIDFIELDER, Player.DEFAULT_AGE, attributes)
    }
}
