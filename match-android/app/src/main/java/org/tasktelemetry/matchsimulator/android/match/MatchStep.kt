package org.tasktelemetry.matchsimulator.android.match

import org.tasktelemetry.matchsimulator.android.dugout.DugoutState
import org.tasktelemetry.matchsimulator.narration.highlights.HighlightBeat
import org.tasktelemetry.matchsimulator.narration.quick.QuickChronicle
import org.tasktelemetry.matchsimulator.narration.quick.QuickStop
import org.tasktelemetry.matchsimulator.narration.topview.MotionSegment

sealed interface MatchStep {

    data class Beat(val beat: HighlightBeat) : MatchStep

    data class Segment(val segment: MotionSegment, val onShown: () -> Unit) : MatchStep

    data class DugoutOpened(val dugout: DugoutState) : MatchStep

    data class DugoutChanged(val dugout: DugoutState) : MatchStep

    data class Outcomes(val lines: List<String>) : MatchStep

    data class Stopped(val stop: QuickStop) : MatchStep

    data class Chronicle(val chronicle: QuickChronicle) : MatchStep

    data class BenchSignalRaised(val label: String) : MatchStep

    data object BenchSignalCleared : MatchStep

    data object DugoutClosed : MatchStep
}
