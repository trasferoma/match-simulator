package org.tasktelemetry.matchsimulator.android.match

import kotlinx.coroutines.flow.first

internal class QuickPlayed(val stops: List<MatchScreenState.AtStop>, val finished: MatchScreenState.Finished)

internal suspend fun MatchViewModel.continueAtEveryStop(): QuickPlayed {
    val stops = mutableListOf<MatchScreenState.AtStop>()
    while (true) {
        val reached = state.first(::isAStopOrTheEnd)
        if (reached is MatchScreenState.Finished) {
            return QuickPlayed(stops, reached)
        }
        if (reached is MatchScreenState.Failed) {
            throw AssertionError("the match failed: ${reached.failure}")
        }
        stops.add(reached as MatchScreenState.AtStop)
        continueMatch()
    }
}

private fun isAStopOrTheEnd(state: MatchScreenState): Boolean =
    state is MatchScreenState.AtStop || state is MatchScreenState.Finished || state is MatchScreenState.Failed
