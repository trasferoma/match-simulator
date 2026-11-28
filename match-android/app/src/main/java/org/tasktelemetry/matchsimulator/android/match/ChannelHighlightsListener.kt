package org.tasktelemetry.matchsimulator.android.match

import kotlinx.coroutines.channels.SendChannel
import kotlinx.coroutines.channels.trySendBlocking
import org.tasktelemetry.matchsimulator.narration.highlights.HighlightBeat
import org.tasktelemetry.matchsimulator.narration.highlights.HighlightsListener
import org.tasktelemetry.matchsimulator.narration.highlights.HighlightsPace
import org.tasktelemetry.matchsimulator.narration.highlights.NarratedSegment

class ChannelHighlightsListener(
    private val pace: HighlightsPace,
    private val steps: SendChannel<MatchStep>,
) : HighlightsListener {

    override fun segmentNarrated(segment: NarratedSegment) {
        val segmentBeats = pace.beatsOf(segment)
        segmentBeats.forEach(::send)
    }

    override fun chronicleFinished() = pace.forgetPendingPause()

    override fun chroniclePaused() = pace.forgetPendingPause()

    private fun send(beat: HighlightBeat) {
        val step = MatchStep.Beat(beat)
        steps.trySendBlocking(step).getOrThrow()
    }
}
