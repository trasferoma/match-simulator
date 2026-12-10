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
import org.tasktelemetry.matchsimulator.narration.field.FullMatchListener
import org.tasktelemetry.matchsimulator.narration.field.FullMatchView
import org.tasktelemetry.matchsimulator.narration.field.LiveFullMatch
import org.tasktelemetry.matchsimulator.narration.highlights.HighlightsConfig
import org.tasktelemetry.matchsimulator.summary.MatchSummary

class LiveFullMatchGame(
    private val prepare: (Squad, Squad, SideSelection, SideSelection) -> PreparedMatch,
    private val handControlTo: (PreparedMatch, MatchSide, DugoutSession) -> PreparedMatch,
    private val match: LiveFullMatch,
    private val format: MatchFormat = MatchFormat.REGULAR,
) : FullMatchGame {

    override fun play(
        home: Squad,
        away: Squad,
        seed: Long,
        selections: MatchSelections,
        listener: FullMatchListener,
        control: HumanControl?,
    ): MatchSummary {
        val prepared = prepare(home, away, selections.home, selections.away)
        val userSide = Optional.ofNullable(control?.side)
        val view = match.createView(prepared, listener, userSide)
        val playable = if (control == null) prepared else handControl(prepared, control, view)
        return playInTheFormat(playable, seed, view)
    }

    private fun playInTheFormat(playable: PreparedMatch, seed: Long, view: FullMatchView): MatchSummary =
        when (format) {
            MatchFormat.REGULAR -> match.play(playable, seed, view)
            MatchFormat.KNOCKOUT -> match.playKnockout(playable, seed, view)
        }

    private fun handControl(prepared: PreparedMatch, control: HumanControl, view: FullMatchView): PreparedMatch {
        val coachName = prepared.names().coachOf(control.side)
        val chronicleAlignment = view::catchUpForPause
        val session = control.sessionFor(coachName, chronicleAlignment)
        return handControlTo(prepared, control.side, session)
    }

    companion object {

        fun standard(config: HighlightsConfig, format: MatchFormat = MatchFormat.REGULAR): LiveFullMatchGame {
            val preparation = MatchPreparation.standard()
            val match = LiveFullMatch.standard(config)
            return LiveFullMatchGame(preparation::prepare, preparation::handControlTo, match, format)
        }
    }
}
