package org.tasktelemetry.matchsimulator.android.match

import java.util.concurrent.Callable
import java.util.concurrent.CancellationException
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.runBlocking
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.tasktelemetry.matchsimulator.narration.quick.QuickChronicle
import org.tasktelemetry.matchsimulator.narration.quick.QuickDecision
import org.tasktelemetry.matchsimulator.narration.quick.QuickStop
import org.tasktelemetry.matchsimulator.narration.quick.QuickStopReason

class ChannelQuickStopListenerTest {

    private val steps = Channel<MatchStep>(Channel.UNLIMITED)
    private val decisions = Channel<QuickDecision>(Channel.UNLIMITED)
    private val listener = ChannelQuickStopListener(steps, decisions)
    private val engine = Executors.newSingleThreadExecutor()
    private val stop = QuickStop(QuickStopReason.GOAL, "Gol", ScriptedSegments.viewAt(1), listOf("Gol!"))

    @AfterEach
    fun stopTheEngineThread() {
        engine.shutdownNow()
    }

    @Test
    fun aStopIsSentToTheScreenAndTheEngineWaitsForTheAnswerOnTheOwnChannel() {
        val answer = engine.submit(Callable<QuickDecision> { listener.stopped(stop) })

        val sent = runBlocking { steps.receive() }
        val doneBeforeTheAnswer = answer.isDone
        decisions.trySend(QuickDecision.OPEN_DUGOUT)

        assertThat(sent).isEqualTo(MatchStep.Stopped(stop))
        assertThat(doneBeforeTheAnswer).isFalse()
        assertThat(answer.get(SAFETY_TIMEOUT_SECONDS, TimeUnit.SECONDS)).isEqualTo(QuickDecision.OPEN_DUGOUT)
    }

    @Test
    fun theAnswerContinueIsReturnedToTheEngine() {
        val answer = engine.submit(Callable<QuickDecision> { listener.stopped(stop) })

        runBlocking { steps.receive() }
        decisions.trySend(QuickDecision.CONTINUE)

        assertThat(answer.get(SAFETY_TIMEOUT_SECONDS, TimeUnit.SECONDS)).isEqualTo(QuickDecision.CONTINUE)
    }

    @Test
    fun cancellingTheChannelsOnLeavingTheMatchUnblocksTheWaitingEngine() {
        val answer = engine.submit(Callable<QuickDecision> { listener.stopped(stop) })

        runBlocking { steps.receive() }
        decisions.cancel()

        assertThatThrownBy { answer.get(SAFETY_TIMEOUT_SECONDS, TimeUnit.SECONDS) }
            .hasCauseInstanceOf(CancellationException::class.java)
    }

    @Test
    fun theCaughtUpChronicleIsSentToTheScreenWithoutWaitingForAnyAnswer() {
        val chronicle = QuickChronicle(ScriptedSegments.viewWithScore(1, 0), listOf("Rigore!"))

        listener.chronicleCaughtUp(chronicle)

        val sent = steps.tryReceive().getOrNull()
        assertThat(sent).isEqualTo(MatchStep.Chronicle(chronicle))
    }

    @Test
    fun theEndOfTheMatchSendsNothingToTheScreen() {
        listener.matchFinished()

        assertThat(steps.tryReceive().getOrNull()).isNull()
    }

    private companion object {

        const val SAFETY_TIMEOUT_SECONDS = 10L
    }
}
