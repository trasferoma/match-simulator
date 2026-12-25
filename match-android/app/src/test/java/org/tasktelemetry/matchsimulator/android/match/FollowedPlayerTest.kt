package org.tasktelemetry.matchsimulator.android.match

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.tasktelemetry.matchsimulator.android.match.ScriptedFrames.anna
import org.tasktelemetry.matchsimulator.android.match.ScriptedFrames.at
import org.tasktelemetry.matchsimulator.android.match.ScriptedFrames.bruno
import org.tasktelemetry.matchsimulator.android.match.ScriptedFrames.carla
import org.tasktelemetry.matchsimulator.android.match.ScriptedFrames.spot
import org.tasktelemetry.matchsimulator.engine.motion.PlayerSpot

private const val REACH = 5f

class FollowedPlayerTest {

    private val picture = PitchPicture()
    private val followed = FollowedPlayer()

    @BeforeEach
    fun drawTwoPlayers() = draw(spot(anna, 20.0, 20.0), spot(bruno, 24.0, 20.0))

    @Test
    fun aTapFollowsTheNearestPlayerWithinReach() {
        tap(23f, 20f)

        assertThat(followed.current?.player).isEqualTo(bruno)
    }

    @Test
    fun aTapOnAnotherPlayerMovesTheChoice() {
        tap(20f, 20f)

        tap(24f, 20f)

        assertThat(followed.current?.player).isEqualTo(bruno)
    }

    @Test
    fun aSecondTapOnTheSamePlayerOrATapOnAnEmptyPointDropsTheChoice() {
        tap(20f, 20f)
        tap(20f, 20f)
        val afterTheSamePlayer = followed.current
        tap(20f, 20f)

        tap(60f, 60f)

        assertThat(afterTheSamePlayer).isNull()
        assertThat(followed.current).isNull()
    }

    @Test
    fun theChoiceStaysWhileThePlayerIsOnThePitchAndGoesWhenHeLeaves() {
        tap(20f, 20f)

        draw(spot(bruno, 30.0, 30.0), spot(anna, 40.0, 40.0))
        followed.dropIfGone(picture)
        val stillOnThePitch = followed.current?.player
        draw(spot(bruno, 30.0, 30.0), spot(carla, 40.0, 40.0))
        followed.dropIfGone(picture)

        assertThat(stillOnThePitch).isEqualTo(anna)
        assertThat(followed.current).isNull()
    }

    private fun draw(vararg spots: PlayerSpot) {
        val frame = at(0.0, spots.toList())
        picture.show(frame, frame, 1f)
    }

    private fun tap(along: Float, across: Float) = followed.tap(picture, along, across, REACH)
}
