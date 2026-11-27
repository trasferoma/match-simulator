package org.tasktelemetry.matchsimulator.android.match

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import org.tasktelemetry.matchsimulator.coach.squad.Squad
import org.tasktelemetry.matchsimulator.narration.highlights.HighlightBeat
import org.tasktelemetry.matchsimulator.narration.highlights.HighlightsConfig
import org.tasktelemetry.matchsimulator.narration.highlights.HighlightsConfigReader
import org.tasktelemetry.matchsimulator.narration.highlights.HighlightsPace
import org.tasktelemetry.matchsimulator.summary.MatchSummary

class MatchViewModel(
    private val config: HighlightsConfig,
    private val game: HighlightsGame,
    private val engineDispatcher: CoroutineDispatcher,
) : ViewModel() {

    private val player = HighlightsPlayer()
    private val beats = Channel<HighlightBeat>(BEAT_BUFFER_SIZE)
    private val summary = CompletableDeferred<MatchSummary>()
    private var started = false

    val state: StateFlow<MatchScreenState> = player.state

    val frameMillis: Int = config.framePause().toMillis().toInt()

    fun start(home: Squad, away: Squad, seed: Long) {
        check(!started) { "the match has already been started" }
        started = true
        viewModelScope.launch(engineDispatcher) { playTheMatch(home, away, seed) }
        viewModelScope.launch { showTheMatch(seed) }
    }

    fun leaveMatch() {
        beats.cancel()
        viewModelScope.coroutineContext.cancelChildren()
    }

    override fun onCleared() {
        beats.cancel()
    }

    private fun playTheMatch(home: Squad, away: Squad, seed: Long) {
        val pace = HighlightsPace(config)
        val listener = ChannelHighlightsListener(pace, beats)
        try {
            val matchSummary = game.play(home, away, seed, listener)
            summary.complete(matchSummary)
            beats.close()
        } catch (cancelled: CancellationException) {
            beats.cancel(cancelled)
            throw cancelled
        } catch (failure: Throwable) {
            beats.close(failure)
        }
    }

    private suspend fun showTheMatch(seed: Long) {
        try {
            showTheMatchUntilItsResult(seed)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Throwable) {
            val report = MatchFailure.of(failure)
            player.fail(report)
        }
    }

    private suspend fun showTheMatchUntilItsResult(seed: Long) {
        player.play(beats)
        val matchSummary = summary.await()
        val result = MatchResult(matchSummary, seed)
        player.showResult(result)
    }

    companion object {

        private const val BEAT_BUFFER_SIZE = 16

        fun standard(): MatchViewModel {
            val config = HighlightsConfigReader().readDefault()
            val game = LiveHighlightsGame.standard(config)
            return MatchViewModel(config, game, Dispatchers.Default)
        }
    }
}
