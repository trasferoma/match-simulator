package org.tasktelemetry.matchsimulator.android.match

import java.util.function.BooleanSupplier
import org.tasktelemetry.matchsimulator.android.dugout.HumanControl
import org.tasktelemetry.matchsimulator.android.selection.MatchSelections
import org.tasktelemetry.matchsimulator.coach.squad.Squad
import org.tasktelemetry.matchsimulator.narration.quick.QuickStopListener
import org.tasktelemetry.matchsimulator.summary.MatchSummary

fun interface QuickMatchGame {

    fun play(
        home: Squad,
        away: Squad,
        seed: Long,
        selections: MatchSelections,
        listener: QuickStopListener,
        control: HumanControl,
        dugoutPending: BooleanSupplier,
    ): MatchSummary
}
