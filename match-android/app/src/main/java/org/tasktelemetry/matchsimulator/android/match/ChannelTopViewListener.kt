package org.tasktelemetry.matchsimulator.android.match

import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.SendChannel
import kotlinx.coroutines.channels.trySendBlocking
import org.tasktelemetry.matchsimulator.narration.topview.MotionSegment
import org.tasktelemetry.matchsimulator.narration.topview.TopViewListener

class ChannelTopViewListener(
    private val steps: SendChannel<MatchStep>,
    private val segmentsAhead: Channel<Unit>,
) : TopViewListener {

    override fun segmentReady(segment: MotionSegment) {
        waitForTheScreen()
        send(segment)
    }

    override fun matchFinished() = Unit

    override fun matchPaused() = Unit

    private fun send(segment: MotionSegment) {
        val step = MatchStep.Segment(segment, ::segmentShown)
        steps.trySendBlocking(step).getOrThrow()
    }

    private fun waitForTheScreen() {
        segmentsAhead.trySendBlocking(Unit).getOrThrow()
    }

    private fun segmentShown() {
        segmentsAhead.tryReceive()
    }
}
