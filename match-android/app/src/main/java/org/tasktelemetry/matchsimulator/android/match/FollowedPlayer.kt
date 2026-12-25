package org.tasktelemetry.matchsimulator.android.match

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.tasktelemetry.matchsimulator.engine.MatchSide
import org.tasktelemetry.matchsimulator.engine.team.Player

data class PlayerTag(val player: Player, val side: MatchSide)

class FollowedPlayer {

    var current by mutableStateOf<PlayerTag?>(null)
        private set

    fun tap(picture: PitchPicture, along: Float, across: Float, reach: Float) {
        val slot = picture.nearestSlot(along, across, reach)
        val tapped = tagAt(picture, slot)
        current = if (tapped == current) null else tapped
    }

    fun dropIfGone(picture: PitchPicture) {
        val followed = current ?: return
        if (picture.slotOf(followed.player, followed.side) == NO_SLOT) {
            current = null
        }
    }

    private fun tagAt(picture: PitchPicture, slot: Int): PlayerTag? {
        if (slot == NO_SLOT) {
            return null
        }
        return PlayerTag(picture.playerAt(slot), picture.sideAt(slot))
    }
}
