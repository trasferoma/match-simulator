package org.tasktelemetry.matchsimulator.android.match

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import org.tasktelemetry.matchsimulator.engine.MatchSide
import org.tasktelemetry.matchsimulator.engine.motion.MotionFrame
import org.tasktelemetry.matchsimulator.engine.motion.PlayerSpot
import org.tasktelemetry.matchsimulator.engine.team.Player

private const val PLAYER_SLOTS = 22
const val NO_SLOT = -1

class PitchPicture {

    private val players = arrayOfNulls<Player>(PLAYER_SLOTS)
    private val sides = Array(PLAYER_SLOTS) { MatchSide.HOME }
    private val alongPositions = FloatArray(PLAYER_SLOTS)
    private val acrossPositions = FloatArray(PLAYER_SLOTS)

    var revision by mutableIntStateOf(0)
        private set

    var playerCount = 0
        private set

    var carrierSlot = NO_SLOT
        private set

    var ballAlong = 0f
        private set

    var ballAcross = 0f
        private set

    var ballHeight = 0f
        private set

    fun playerAt(slot: Int): Player = checkNotNull(players[slot]) { "no player is drawn in slot $slot" }

    fun sideAt(slot: Int): MatchSide = sides[slot]

    fun alongAt(slot: Int): Float = alongPositions[slot]

    fun acrossAt(slot: Int): Float = acrossPositions[slot]

    fun slotOf(player: Player, side: MatchSide): Int {
        for (slot in 0 until playerCount) {
            if (players[slot] === player && sides[slot] == side) {
                return slot
            }
        }
        return NO_SLOT
    }

    fun nearestSlot(along: Float, across: Float, reach: Float): Int {
        var nearest = NO_SLOT
        var nearestSquared = reach * reach
        for (slot in 0 until playerCount) {
            val alongGap = alongPositions[slot] - along
            val acrossGap = acrossPositions[slot] - across
            val squared = alongGap * alongGap + acrossGap * acrossGap
            if (squared <= nearestSquared) {
                nearest = slot
                nearestSquared = squared
            }
        }
        return nearest
    }

    fun show(from: MotionFrame, to: MotionFrame, progress: Float) {
        placePlayers(from, to, progress)
        placeBall(from, to, progress)
        revision++
    }

    private fun placePlayers(from: MotionFrame, to: MotionFrame, progress: Float) {
        val targets = to.players()
        playerCount = targets.size
        for (slot in 0 until playerCount) {
            val target = targets[slot]
            val start = spotOf(target, from, slot)
            players[slot] = target.player()
            sides[slot] = target.side()
            alongPositions[slot] = between(start.x(), target.x(), progress)
            acrossPositions[slot] = between(start.y(), target.y(), progress)
        }
    }

    private fun spotOf(target: PlayerSpot, earlier: MotionFrame, expectedIndex: Int): PlayerSpot {
        val spots = earlier.players()
        if (expectedIndex < spots.size && isSamePlayer(spots[expectedIndex], target)) {
            return spots[expectedIndex]
        }
        for (index in 0 until spots.size) {
            if (isSamePlayer(spots[index], target)) {
                return spots[index]
            }
        }
        return target
    }

    private fun isSamePlayer(one: PlayerSpot, other: PlayerSpot): Boolean =
        one.player() === other.player() && one.side() == other.side()

    private fun placeBall(from: MotionFrame, to: MotionFrame, progress: Float) {
        val start = from.ball()
        val end = to.ball()
        ballAlong = between(start.x(), end.x(), progress)
        ballAcross = between(start.y(), end.y(), progress)
        ballHeight = between(start.height(), end.height(), progress)
        val holding = if (progress < 1f) start else end
        val carrier = holding.carrier().orElse(null)
        carrierSlot = if (carrier == null) NO_SLOT else slotOf(carrier.player(), carrier.side())
    }

    private fun between(start: Double, end: Double, progress: Float): Float =
        (start + (end - start) * progress).toFloat()
}
