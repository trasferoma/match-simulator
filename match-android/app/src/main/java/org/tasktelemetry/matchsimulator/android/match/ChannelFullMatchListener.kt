package org.tasktelemetry.matchsimulator.android.match

import kotlinx.coroutines.channels.SendChannel
import kotlinx.coroutines.channels.trySendBlocking
import org.tasktelemetry.matchsimulator.narration.field.FullMatchListener
import org.tasktelemetry.matchsimulator.narration.highlights.HighlightBeat

class ChannelFullMatchListener(private val steps: SendChannel<MatchStep>) : FullMatchListener {

    override fun beatsReady(beats: List<HighlightBeat>) = beats.forEach(::send)

    override fun matchFinished() = Unit

    override fun matchPaused() = Unit

    private fun send(beat: HighlightBeat) {
        val step = MatchStep.Beat(beat)
        steps.trySendBlocking(step).getOrThrow()
    }
}
