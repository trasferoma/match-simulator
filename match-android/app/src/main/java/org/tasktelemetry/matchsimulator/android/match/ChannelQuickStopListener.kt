package org.tasktelemetry.matchsimulator.android.match

import kotlinx.coroutines.channels.ReceiveChannel
import kotlinx.coroutines.channels.SendChannel
import kotlinx.coroutines.channels.trySendBlocking
import kotlinx.coroutines.runBlocking
import org.tasktelemetry.matchsimulator.narration.quick.QuickChronicle
import org.tasktelemetry.matchsimulator.narration.quick.QuickDecision
import org.tasktelemetry.matchsimulator.narration.quick.QuickStop
import org.tasktelemetry.matchsimulator.narration.quick.QuickStopListener

class ChannelQuickStopListener(
    private val steps: SendChannel<MatchStep>,
    private val decisions: ReceiveChannel<QuickDecision>,
) : QuickStopListener {

    override fun stopped(stop: QuickStop): QuickDecision {
        val step = MatchStep.Stopped(stop)
        send(step)
        return awaitDecision()
    }

    override fun chronicleCaughtUp(chronicle: QuickChronicle) {
        val step = MatchStep.Chronicle(chronicle)
        send(step)
    }

    override fun matchFinished() = Unit

    private fun awaitDecision(): QuickDecision = runBlocking { decisions.receive() }

    private fun send(step: MatchStep) {
        steps.trySendBlocking(step).getOrThrow()
    }
}
