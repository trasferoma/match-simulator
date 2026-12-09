package org.tasktelemetry.matchsimulator.android.match

import org.tasktelemetry.matchsimulator.android.dugout.HumanControl
import org.tasktelemetry.matchsimulator.android.selection.MatchSelections
import org.tasktelemetry.matchsimulator.coach.human.DugoutSession
import org.tasktelemetry.matchsimulator.coach.lineup.SideSelection
import org.tasktelemetry.matchsimulator.coach.squad.Squad
import org.tasktelemetry.matchsimulator.engine.MatchSide
import org.tasktelemetry.matchsimulator.live.MatchPreparation
import org.tasktelemetry.matchsimulator.live.PreparedMatch
import org.tasktelemetry.matchsimulator.narration.highlights.HighlightsConfig
import org.tasktelemetry.matchsimulator.narration.highlights.HighlightsListener
import org.tasktelemetry.matchsimulator.narration.highlights.LiveHighlights
import org.tasktelemetry.matchsimulator.narration.highlights.LiveHighlightsMatch
import org.tasktelemetry.matchsimulator.summary.MatchSummary

class LiveHighlightsGame(
    private val prepare: (Squad, Squad, SideSelection, SideSelection) -> PreparedMatch,
    private val handControlTo: (PreparedMatch, MatchSide, DugoutSession) -> PreparedMatch,
    private val match: LiveHighlightsMatch,
) : HighlightsGame {

    override fun play(
        home: Squad,
        away: Squad,
        seed: Long,
        selections: MatchSelections,
        listener: HighlightsListener,
        control: HumanControl?,
    ): MatchSummary {
        val prepared = prepare(home, away, selections.home, selections.away)
        val liveHighlights = match.createLiveHighlights(prepared, listener)
        val playable = if (control == null) prepared else handControl(prepared, control, liveHighlights)
        return match.play(playable, seed, liveHighlights)
    }

    private fun handControl(
        prepared: PreparedMatch,
        control: HumanControl,
        liveHighlights: LiveHighlights,
    ): PreparedMatch {
        val coachName = prepared.names().coachOf(control.side)
        val chronicleAlignment = liveHighlights::catchUpForPause
        val session = control.sessionFor(coachName, chronicleAlignment)
        return handControlTo(prepared, control.side, session)
    }

    companion object {

        fun standard(config: HighlightsConfig): LiveHighlightsGame {
            val match = LiveHighlightsMatch.standard(config)
            return around(match)
        }

        fun standardWithReplays(config: HighlightsConfig): LiveHighlightsGame {
            val match = LiveHighlightsMatch.standardWithReplays(config)
            return around(match)
        }

        private fun around(match: LiveHighlightsMatch): LiveHighlightsGame {
            val preparation = MatchPreparation.standard()
            return LiveHighlightsGame(preparation::prepare, preparation::handControlTo, match)
        }
    }
}
