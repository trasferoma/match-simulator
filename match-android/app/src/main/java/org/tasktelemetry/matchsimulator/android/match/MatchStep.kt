package org.tasktelemetry.matchsimulator.android.match

import org.tasktelemetry.matchsimulator.android.dugout.DugoutState
import org.tasktelemetry.matchsimulator.narration.highlights.HighlightBeat

sealed interface MatchStep {

    data class Beat(val beat: HighlightBeat) : MatchStep

    data class DugoutOpened(val dugout: DugoutState) : MatchStep

    data class DugoutChanged(val dugout: DugoutState) : MatchStep

    data class Outcomes(val lines: List<String>) : MatchStep

    data object DugoutClosed : MatchStep
}
