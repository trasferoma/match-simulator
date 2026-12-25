package org.tasktelemetry.matchsimulator.android.match

import kotlinx.coroutines.flow.first

internal class QuickPlayed(val stops: List<MatchScreenState.AtStop>, val finished: MatchScreenState.Finished)

internal suspend fun MatchViewModel.continueAtEveryStop(): QuickPlayed {
    val stops = mutableListOf<MatchScreenState.AtStop>()
    var halfTimeDugoutResumed = false
    while (true) {
        val reached = state.first(::isAPauseOrTheEnd)
        if (reached is MatchScreenState.Finished) {
            return QuickPlayed(stops, reached)
        }
        if (reached is MatchScreenState.Failed) {
            throw AssertionError("the match failed: ${reached.failure}")
        }
        if (reached is MatchScreenState.InDugout) {
            check(!halfTimeDugoutResumed) { "the dugout opened again without being requested" }
            halfTimeDugoutResumed = true
            resumeFromTheDugout()
            continue
        }
        stops.add(reached as MatchScreenState.AtStop)
        continueMatch()
    }
}

private suspend fun MatchViewModel.resumeFromTheDugout() {
    resume()
    state.first { it !is MatchScreenState.InDugout }
}

private fun isAPauseOrTheEnd(state: MatchScreenState): Boolean =
    state is MatchScreenState.AtStop ||
        state is MatchScreenState.InDugout ||
        state is MatchScreenState.Finished ||
        state is MatchScreenState.Failed
