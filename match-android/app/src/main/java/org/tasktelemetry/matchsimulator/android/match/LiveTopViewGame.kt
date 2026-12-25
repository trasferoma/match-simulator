package org.tasktelemetry.matchsimulator.android.match

import java.util.Optional
import org.tasktelemetry.matchsimulator.android.dugout.HumanControl
import org.tasktelemetry.matchsimulator.android.selection.MatchSelections
import org.tasktelemetry.matchsimulator.coach.human.DugoutSession
import org.tasktelemetry.matchsimulator.coach.lineup.SideSelection
import org.tasktelemetry.matchsimulator.coach.squad.Squad
import org.tasktelemetry.matchsimulator.engine.MatchFormat
import org.tasktelemetry.matchsimulator.engine.MatchSide
import org.tasktelemetry.matchsimulator.live.MatchPreparation
import org.tasktelemetry.matchsimulator.live.PreparedMatch
import org.tasktelemetry.matchsimulator.narration.highlights.HighlightsConfig
import org.tasktelemetry.matchsimulator.narration.topview.LiveTopViewMatch
import org.tasktelemetry.matchsimulator.narration.topview.TopViewListener
import org.tasktelemetry.matchsimulator.narration.topview.TopViewNarrator
import org.tasktelemetry.matchsimulator.summary.MatchSummary

class LiveTopViewGame(
    private val prepare: (Squad, Squad, SideSelection, SideSelection) -> PreparedMatch,
    private val handControlTo: (PreparedMatch, MatchSide, DugoutSession) -> PreparedMatch,
    private val match: LiveTopViewMatch,
    private val format: MatchFormat = MatchFormat.REGULAR,
) : TopViewGame {

    override fun play(
        home: Squad,
        away: Squad,
        seed: Long,
        selections: MatchSelections,
        listener: TopViewListener,
        control: HumanControl?,
    ): MatchSummary {
        val prepared = prepare(home, away, selections.home, selections.away)
        val userSide = Optional.ofNullable(control?.side)
        val view = match.createView(prepared, listener, userSide)
        val playable = if (control == null) prepared else handControl(prepared, control, view)
        return playInTheFormat(playable, seed, view)
    }

    private fun playInTheFormat(playable: PreparedMatch, seed: Long, view: TopViewNarrator): MatchSummary =
        when (format) {
            MatchFormat.REGULAR -> match.play(playable, seed, view)
            MatchFormat.KNOCKOUT -> match.playKnockout(playable, seed, view)
        }

    private fun handControl(prepared: PreparedMatch, control: HumanControl, view: TopViewNarrator): PreparedMatch {
        val coachName = prepared.names().coachOf(control.side)
        val chronicleAlignment = view::catchUpForPause
        val session = control.sessionFor(coachName, chronicleAlignment)
        return handControlTo(prepared, control.side, session)
    }

    companion object {

        fun standard(config: HighlightsConfig, format: MatchFormat = MatchFormat.REGULAR): LiveTopViewGame {
            val preparation = MatchPreparation.standard()
            val match = LiveTopViewMatch.standard(config)
            return LiveTopViewGame(preparation::prepare, preparation::handControlTo, match, format)
        }
    }
}
