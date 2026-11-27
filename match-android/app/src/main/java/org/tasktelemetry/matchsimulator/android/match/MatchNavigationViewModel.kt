package org.tasktelemetry.matchsimulator.android.match

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class PlayingMatch(val seed: Long, val key: String)

class MatchNavigationViewModel : ViewModel() {

    private val playing = MutableStateFlow<PlayingMatch?>(null)
    private var matchesStarted = 0

    val match: StateFlow<PlayingMatch?> = playing.asStateFlow()

    fun startMatch(seed: Long) {
        matchesStarted += 1
        playing.value = PlayingMatch(seed, "match-$matchesStarted")
    }

    fun backToSelection() {
        playing.value = null
    }
}
