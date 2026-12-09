package org.tasktelemetry.matchsimulator.android.match

import org.tasktelemetry.matchsimulator.android.dugout.HumanControl
import org.tasktelemetry.matchsimulator.android.selection.MatchSelections
import org.tasktelemetry.matchsimulator.coach.squad.Squad
import org.tasktelemetry.matchsimulator.narration.highlights.HighlightsListener
import org.tasktelemetry.matchsimulator.summary.MatchSummary

fun interface HighlightsGame {

    fun play(
        home: Squad,
        away: Squad,
        seed: Long,
        selections: MatchSelections,
        listener: HighlightsListener,
        control: HumanControl?,
    ): MatchSummary
}
