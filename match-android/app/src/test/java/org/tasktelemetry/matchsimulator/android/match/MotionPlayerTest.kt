package org.tasktelemetry.matchsimulator.android.match

import java.time.Duration
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.tasktelemetry.matchsimulator.android.match.ScriptedFrames.anna
import org.tasktelemetry.matchsimulator.android.match.ScriptedFrames.at
import org.tasktelemetry.matchsimulator.android.match.ScriptedFrames.bruno
import org.tasktelemetry.matchsimulator.android.match.ScriptedFrames.spot
import org.tasktelemetry.matchsimulator.engine.motion.MotionFrame
import org.tasktelemetry.matchsimulator.engine.state.MatchPeriod
import org.tasktelemetry.matchsimulator.narration.topview.MotionSegment

@OptIn(ExperimentalCoroutinesApi::class)
class MotionPlayerTest {

    private val motion = MotionPlayer()
    private val eightSecondsOfGame = listOf(at(0.0, ballAlong = 0.0), at(8.0, ballAlong = 80.0))

    @ParameterizedTest
    @CsvSource("X4, 2000", "X8, 1000", "X16, 500")
    fun theMovementLastsItsGameTimeDividedByTheSpeed(speed: PlaybackSpeed, expectedMillis: Long) = runTest {
        motion.chooseSpeed(speed)
        val movement = playing(eightSecondsOfGame)

        advance(expectedMillis - 1)
        val justBeforeTheEnd = movement.isCompleted
        advance(1)

        assertThat(justBeforeTheEnd).isFalse()
        assertThat(movement.isCompleted).isTrue()
    }

    @Test
    fun aSpeedChangedHalfWayAppliesToWhatIsLeft() = runTest {
        val movement = playing(listOf(at(0.0, ballAlong = 0.0), at(16.0, ballAlong = 80.0)))

        advance(1000)
        val halfWay = motion.picture.ballAlong
        motion.chooseSpeed(PlaybackSpeed.X16)
        advance(500)

        assertThat(halfWay).isEqualTo(40f)
        assertThat(movement.isCompleted).isTrue()
    }

    @Test
    fun aChangeOfPeriodIsJumpedAndNotMovedThrough() = runTest {
        playing(listOf(at(2700.0, ballAlong = 90.0)))

        val secondHalf = playing(listOf(at(0.0, ballAlong = 52.5, period = MatchPeriod.SECOND_HALF)))

        assertThat(secondHalf.isCompleted).isTrue()
        assertThat(motion.picture.ballAlong).isEqualTo(52.5f)
    }

    @Test
    fun aPlayerWhoComesInIsNotMovedFromThePlaceOfTheOneWhoLeaves() = runTest {
        val before = at(0.0, listOf(spot(anna, 10.0, 10.0)))
        val after = at(8.0, listOf(spot(bruno, 50.0, 0.0)))
        val movement = playing(listOf(before, after))

        advance(500)

        assertThat(motion.picture.alongAt(0)).isEqualTo(50f)
        assertThat(motion.picture.acrossAt(0)).isEqualTo(0f)
        movement.cancel()
    }

    @Test
    fun aLongStandstillLastsLittleAndItsEventIsToldOnce() = runTest {
        motion.chooseSpeed(PlaybackSpeed.X4)
        val screen = HighlightsPlayer(motion = motion)
        val steps = Channel<MatchStep>(Channel.UNLIMITED)
        val standing = listOf(spot(anna, 10.0, 10.0))
        val frames = listOf(0.0, 30.0, 60.0, 90.0).map { at(it, standing, stopped = true) }
        val injury = segment(frames, column = 1, lines = listOf("Infortunio!"))
        steps.trySend(MatchStep.Segment(injury) {})
        val showing = launch { screen.play(steps) }
        runCurrent()

        advance(1999)
        val justBeforeTheEnd = screen.state.value.lines
        advance(1)
        val atTheEnd = screen.state.value.lines
        advance(2000)
        val later = screen.state.value.lines
        showing.cancel()

        assertThat(justBeforeTheEnd).isEmpty()
        assertThat(atTheEnd).containsExactly("Infortunio!")
        assertThat(later).containsExactly("Infortunio!")
    }

    @Test
    fun aStoppageWhereSomeoneMovesIsNotShortened() = runTest {
        val frames = listOf(0.0, 8.0, 16.0).map { at(it, listOf(spot(anna, it, 10.0)), stopped = true) }
        val movement = playing(frames)

        advance(1999)
        val justBeforeTheEnd = movement.isCompleted
        advance(1)

        assertThat(justBeforeTheEnd).isFalse()
        assertThat(movement.isCompleted).isTrue()
    }

    @Test
    fun linesAndScoreboardAppearOnlyAfterTheMovement() = runTest {
        val screen = HighlightsPlayer(motion = motion)
        val steps = Channel<MatchStep>(Channel.UNLIMITED)
        val opening = segment(listOf(at(0.0)), column = 1, lines = emptyList())
        val goal = segment(listOf(at(8.0)), column = 2, lines = listOf("Gol!"))
        steps.trySend(MatchStep.Segment(opening) {})
        steps.trySend(MatchStep.Segment(goal) {})
        val showing = launch { screen.play(steps) }
        runCurrent()

        val duringTheMovement = screen.state.value
        advance(1000)
        val afterTheMovement = screen.state.value
        showing.cancel()

        assertThat(duringTheMovement.lines).isEmpty()
        assertThat((duringTheMovement as MatchScreenState.Playing).pitch).isEqualTo(ScriptedSegments.viewAt(1))
        assertThat(afterTheMovement.lines).containsExactly("Gol!")
        assertThat((afterTheMovement as MatchScreenState.Playing).pitch).isEqualTo(ScriptedSegments.viewAt(2))
    }

    private fun segment(frames: List<MotionFrame>, column: Int, lines: List<String>): MotionSegment =
        MotionSegment(frames, ScriptedSegments.viewAt(column), lines, Duration.ZERO)

    private fun TestScope.playing(frames: List<MotionFrame>): Job {
        val movement = launch { motion.play(frames) }
        runCurrent()
        return movement
    }

    private fun TestScope.advance(millis: Long) {
        motion.advance(millis * NANOS_PER_MILLI)
        runCurrent()
    }

    private companion object {
        const val NANOS_PER_MILLI = 1_000_000L
    }
}
