package org.tasktelemetry.matchsimulator.android.match

import org.tasktelemetry.matchsimulator.coach.squad.Squad
import org.tasktelemetry.matchsimulator.live.MatchPreparation
import org.tasktelemetry.matchsimulator.live.PreparedMatch
import org.tasktelemetry.matchsimulator.narration.highlights.HighlightsConfig
import org.tasktelemetry.matchsimulator.narration.highlights.HighlightsListener
import org.tasktelemetry.matchsimulator.narration.highlights.LiveHighlightsMatch
import org.tasktelemetry.matchsimulator.summary.MatchSummary

class LiveHighlightsGame(
    private val prepare: (Squad, Squad) -> PreparedMatch,
    private val match: LiveHighlightsMatch,
) : HighlightsGame {

    override fun play(home: Squad, away: Squad, seed: Long, listener: HighlightsListener): MatchSummary {
        val prepared = prepare(home, away)
        val liveHighlights = match.createLiveHighlights(prepared, listener)
        return match.play(prepared, seed, liveHighlights)
    }

    companion object {

        fun standard(config: HighlightsConfig): LiveHighlightsGame {
            val preparation = MatchPreparation.standard()
            val match = LiveHighlightsMatch.standard(config)
            return LiveHighlightsGame(preparation::prepare, match)
        }
    }
}
