package org.tasktelemetry.matchsimulator.android.match

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource
import org.tasktelemetry.matchsimulator.android.dugout.DugoutGate
import org.tasktelemetry.matchsimulator.android.dugout.DugoutRequest
import org.tasktelemetry.matchsimulator.android.dugout.DugoutState
import org.tasktelemetry.matchsimulator.dugout.DugoutView
import org.tasktelemetry.matchsimulator.narration.highlights.HighlightBeat
import org.tasktelemetry.matchsimulator.narration.quick.QuickStop
import org.tasktelemetry.matchsimulator.narration.quick.QuickStopReason

@OptIn(ExperimentalCoroutinesApi::class)
class HighlightsPlayerBenchSignalTest {

    private val gate = DugoutGate()
    private val player = HighlightsPlayer(gate)
    private val steps = Channel<MatchStep>(Channel.UNLIMITED)
    private val view = ScriptedSegments.viewAt(1)
    private val dugoutState = DugoutState(
        DugoutView(emptyList(), emptyList(), emptyList(), emptyList(), emptyList()), null, null,
    )

    @Test
    fun theSignalArrivesAsAStepAndSurvivesTheBeatsOfTheChronicleAndTheLeavingOfAStop() = runTest {
        val playing = launch(UnconfinedTestDispatcher(testScheduler)) { player.play(steps) }
        steps.send(MatchStep.Beat(HighlightBeat.Show.field("field", view)))

        steps.send(MatchStep.BenchSignalRaised("Centrocampo"))
        val raised = (player.state.value as MatchScreenState.Playing).benchSignal
        steps.send(MatchStep.Beat(HighlightBeat.Show("field", view, "a line")))
        val afterAShow = (player.state.value as MatchScreenState.Playing).benchSignal
        steps.send(MatchStep.Beat(HighlightBeat.Possession(view, "possession")))
        val afterPossession = (player.state.value as MatchScreenState.Playing).benchSignal
        steps.send(MatchStep.Stopped(QuickStop(QuickStopReason.GOAL, "Gol", view, listOf("Gol"))))
        val atStop = (player.state.value as MatchScreenState.AtStop).benchSignal
        player.leaveStop()
        val afterLeavingTheStop = (player.state.value as MatchScreenState.Playing).benchSignal
        steps.close()
        playing.join()

        assertThat(raised).isEqualTo(BenchSignalView(1, "Centrocampo"))
        assertThat(afterAShow).isEqualTo(raised)
        assertThat(afterPossession).isEqualTo(raised)
        assertThat(atStop).isEqualTo(raised)
        assertThat(afterLeavingTheStop).isEqualTo(raised)
    }

    @Test
    fun everySignalRaisedHasANewIdEvenWithTheSameLabelAndTheClearingTurnsItOff() = runTest {
        val playing = launch(UnconfinedTestDispatcher(testScheduler)) { player.play(steps) }
        steps.send(MatchStep.Beat(HighlightBeat.Show.field("field", view)))

        steps.send(MatchStep.BenchSignalRaised("Attacco isolato"))
        val first = (player.state.value as MatchScreenState.Playing).benchSignal
        steps.send(MatchStep.BenchSignalRaised("Attacco isolato"))
        val second = (player.state.value as MatchScreenState.Playing).benchSignal
        steps.send(MatchStep.BenchSignalCleared)
        val cleared = (player.state.value as MatchScreenState.Playing).benchSignal
        steps.close()
        playing.join()

        assertThat(first!!.id).isNotEqualTo(second!!.id)
        assertThat(cleared).isNull()
    }

    @Test
    fun openingTheDugoutTurnsTheSignalOffAndItDoesNotComeBackWhenTheDugoutCloses() = runTest {
        gate.enable()
        val playing = launch(UnconfinedTestDispatcher(testScheduler)) { player.play(steps) }
        steps.send(MatchStep.Beat(HighlightBeat.Show.field("field", view)))
        steps.send(MatchStep.BenchSignalRaised("Centrocampo"))

        steps.send(MatchStep.DugoutOpened(dugoutState))
        steps.send(MatchStep.DugoutClosed)
        val afterClosing = player.state.value as MatchScreenState.Playing
        steps.close()
        playing.join()

        assertThat(afterClosing.benchSignal).isNull()
    }

    @ParameterizedTest
    @EnumSource(DugoutRequest::class)
    fun theSignalIsShownOnlyWhileTheDugoutCanBeRequested(request: DugoutRequest) {
        val signal = BenchSignalView(1, "Centrocampo")
        val playing = MatchScreenState.Playing(view, emptyList(), request, benchSignal = signal)

        val expected = if (request == DugoutRequest.AVAILABLE) signal else null
        assertThat(playing.shownBenchSignal).isEqualTo(expected)
    }
}
