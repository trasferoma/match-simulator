package org.tasktelemetry.matchsimulator.android.match

import org.tasktelemetry.matchsimulator.android.dugout.HumanControl
import org.tasktelemetry.matchsimulator.android.selection.MatchSelections
import org.tasktelemetry.matchsimulator.coach.squad.Squad
import org.tasktelemetry.matchsimulator.narration.field.FullMatchListener
import org.tasktelemetry.matchsimulator.summary.MatchSummary

fun interface FullMatchGame {

    fun play(
        home: Squad,
        away: Squad,
        seed: Long,
        selections: MatchSelections,
        listener: FullMatchListener,
        control: HumanControl?,
    ): MatchSummary
}
