package org.tasktelemetry.matchsimulator.android.match

import kotlinx.coroutines.channels.ReceiveChannel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.tasktelemetry.matchsimulator.narration.highlights.HighlightBeat

class HighlightsPlayer {

    private val screen = MutableStateFlow<MatchScreenState>(MatchScreenState.Starting)

    val state: StateFlow<MatchScreenState> = screen.asStateFlow()

    suspend fun play(beats: ReceiveChannel<HighlightBeat>) {
        for (beat in beats) {
            playBeat(beat)
        }
    }

    fun showResult(result: MatchResult) {
        val current = screen.value
        check(current is MatchScreenState.Playing) { "the result needs a field to be shown on, but nothing was shown" }
        screen.value = MatchScreenState.Finished(current.pitch, current.lines, result)
    }

    fun fail(failure: MatchFailure) {
        screen.value = MatchScreenState.Failed(failure)
    }

    private suspend fun playBeat(beat: HighlightBeat) {
        when (beat) {
            is HighlightBeat.Show -> show(beat)
            is HighlightBeat.Wait -> waitFor(beat)
        }
    }

    private fun show(show: HighlightBeat.Show) {
        val toldSoFar = screen.value.lines
        val told = if (show.hasText()) toldSoFar + show.text() else toldSoFar
        screen.value = MatchScreenState.Playing(show.view(), told)
    }

    private suspend fun waitFor(wait: HighlightBeat.Wait) {
        val millis = wait.duration().toMillis()
        delay(millis)
    }
}
