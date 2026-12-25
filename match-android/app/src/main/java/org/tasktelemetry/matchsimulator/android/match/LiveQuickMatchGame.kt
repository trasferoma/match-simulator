package org.tasktelemetry.matchsimulator.android.match

import java.util.function.BooleanSupplier
import org.tasktelemetry.matchsimulator.android.dugout.HumanControl
import org.tasktelemetry.matchsimulator.android.selection.MatchEngineChoice
import org.tasktelemetry.matchsimulator.android.selection.MatchSelections
import org.tasktelemetry.matchsimulator.coach.human.DugoutSession
import org.tasktelemetry.matchsimulator.coach.lineup.SideSelection
import org.tasktelemetry.matchsimulator.coach.squad.Squad
import org.tasktelemetry.matchsimulator.engine.MatchFormat
import org.tasktelemetry.matchsimulator.engine.MatchSide
import org.tasktelemetry.matchsimulator.live.MatchPreparation
import org.tasktelemetry.matchsimulator.live.PreparedMatch
import org.tasktelemetry.matchsimulator.narration.quick.LiveQuickMatch
import org.tasktelemetry.matchsimulator.narration.quick.QuickMatchView
import org.tasktelemetry.matchsimulator.narration.quick.QuickStopListener
import org.tasktelemetry.matchsimulator.summary.MatchSummary

class LiveQuickMatchGame(
    private val prepare: (Squad, Squad, SideSelection, SideSelection) -> PreparedMatch,
    private val handControlTo: (PreparedMatch, MatchSide, DugoutSession) -> PreparedMatch,
    private val match: LiveQuickMatch,
    private val format: MatchFormat = MatchFormat.REGULAR,
) : QuickMatchGame {

    override fun play(
        home: Squad,
        away: Squad,
        seed: Long,
        selections: MatchSelections,
        listener: QuickStopListener,
        control: HumanControl,
        dugoutPending: BooleanSupplier,
    ): MatchSummary {
        val prepared = prepare(home, away, selections.home, selections.away)
        val view = match.createView(prepared, control.side, dugoutPending, true, listener)
        val playable = handControl(prepared, control, view)
        return playInTheFormat(playable, seed, view)
    }

    private fun playInTheFormat(playable: PreparedMatch, seed: Long, view: QuickMatchView): MatchSummary =
        when (format) {
            MatchFormat.REGULAR -> match.play(playable, seed, view)
            MatchFormat.KNOCKOUT -> match.playKnockout(playable, seed, view)
        }

    private fun handControl(prepared: PreparedMatch, control: HumanControl, view: QuickMatchView): PreparedMatch {
        val coachName = prepared.names().coachOf(control.side)
        val chronicleAlignment = view::catchUpForPause
        val session = control.sessionFor(coachName, chronicleAlignment)
        return handControlTo(prepared, control.side, session)
    }

    companion object {

        fun standard(
            format: MatchFormat = MatchFormat.REGULAR,
            engine: MatchEngineChoice = MatchEngineChoice.CURRENT,
        ): LiveQuickMatchGame {
            val preparation = MatchPreparation.standard()
            val simulationEngine = engine.createEngine()
            val match = LiveQuickMatch.standard(simulationEngine)
            return LiveQuickMatchGame(preparation::prepare, preparation::handControlTo, match, format)
        }
    }
}
