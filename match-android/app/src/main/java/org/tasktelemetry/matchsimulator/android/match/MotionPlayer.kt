package org.tasktelemetry.matchsimulator.android.match

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CompletableDeferred
import org.tasktelemetry.matchsimulator.engine.motion.MotionFrame

private const val NANOS_PER_SECOND = 1_000_000_000.0
private const val LONGEST_STANDSTILL_GAME_SECONDS = 8.0

class MotionPlayer {

    val picture = PitchPicture()

    val followed = FollowedPlayer()

    var speed by mutableStateOf(PlaybackSpeed.DEFAULT)
        private set

    private var frames: List<MotionFrame> = emptyList()
    private var nextIndex = 0
    private var reached: MotionFrame? = null
    private var pendingGameSeconds = 0.0
    private var standstillGameSeconds = 0.0
    private var movement = CompletableDeferred<Unit>()

    fun chooseSpeed(chosen: PlaybackSpeed) {
        speed = chosen
    }

    suspend fun play(segmentFrames: List<MotionFrame>) {
        val started = CompletableDeferred<Unit>()
        movement = started
        frames = segmentFrames
        nextIndex = 0
        pendingGameSeconds = 0.0
        moveOn()
        started.await()
    }

    fun advance(elapsedNanos: Long) {
        if (nextIndex >= frames.size) {
            return
        }
        pendingGameSeconds += elapsedNanos / NANOS_PER_SECOND * speed.factor
        moveOn()
    }

    fun tap(along: Float, across: Float, reach: Float) = followed.tap(picture, along, across, reach)

    private fun moveOn() {
        while (nextIndex < frames.size) {
            val target = frames[nextIndex]
            val start = reached ?: target
            val standstill = isStandstill(start, target)
            val gap = shownSecondsBetween(start, target, standstill)
            if (pendingGameSeconds < gap) {
                val progress = (pendingGameSeconds / gap).toFloat()
                show(start, target, progress)
                return
            }
            reach(target, gap)
            countStandstill(standstill, gap)
        }
        completeTheMovement()
    }

    private fun reach(target: MotionFrame, gap: Double) {
        pendingGameSeconds -= gap
        reached = target
        nextIndex++
        if (nextIndex == frames.size) {
            show(target, target, 1f)
        }
    }

    private fun countStandstill(standstill: Boolean, gap: Double) {
        standstillGameSeconds = if (standstill) standstillGameSeconds + gap else 0.0
    }

    private fun completeTheMovement() {
        movement.complete(Unit)
    }

    private fun show(from: MotionFrame, to: MotionFrame, progress: Float) {
        picture.show(from, to, progress)
        followed.dropIfGone(picture)
    }

    private fun shownSecondsBetween(from: MotionFrame, to: MotionFrame, standstill: Boolean): Double {
        val played = gameSecondsBetween(from, to)
        if (!standstill) {
            return played
        }
        val leftToShow = LONGEST_STANDSTILL_GAME_SECONDS - standstillGameSeconds
        return played.coerceAtMost(leftToShow)
    }

    private fun isStandstill(from: MotionFrame, to: MotionFrame): Boolean =
        from.stopped() && to.stopped() && isBallStill(from, to) && arePlayersStill(from, to)

    private fun isBallStill(from: MotionFrame, to: MotionFrame): Boolean {
        val start = from.ball()
        val end = to.ball()
        return start.x() == end.x() && start.y() == end.y() && start.height() == end.height()
    }

    private fun arePlayersStill(from: MotionFrame, to: MotionFrame): Boolean {
        val starts = from.players()
        val ends = to.players()
        if (starts.size != ends.size) {
            return false
        }
        for (index in 0 until ends.size) {
            val start = starts[index]
            val end = ends[index]
            if (start.player() !== end.player() || start.x() != end.x() || start.y() != end.y()) {
                return false
            }
        }
        return true
    }

    private fun gameSecondsBetween(from: MotionFrame, to: MotionFrame): Double {
        if (from.period() != to.period()) {
            return 0.0
        }
        return (to.periodSeconds() - from.periodSeconds()).coerceAtLeast(0.0)
    }
}
