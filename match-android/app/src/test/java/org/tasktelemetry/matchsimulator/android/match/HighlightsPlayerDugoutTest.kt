package org.tasktelemetry.matchsimulator.android.match

import java.time.Duration
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.tasktelemetry.matchsimulator.android.dugout.DugoutGate
import org.tasktelemetry.matchsimulator.android.dugout.DugoutRequest
import org.tasktelemetry.matchsimulator.android.dugout.DugoutState
import org.tasktelemetry.matchsimulator.dugout.DugoutView
import org.tasktelemetry.matchsimulator.narration.highlights.HighlightBeat

@OptIn(ExperimentalCoroutinesApi::class)
class HighlightsPlayerDugoutTest {

    private val gate = DugoutGate()
    private val player = HighlightsPlayer(gate)
    private val steps = Channel<MatchStep>(Channel.UNLIMITED)
    private val openingScene = ScriptedSegments.sceneWithBallAt(0.5)
    private val movedScene = ScriptedSegments.sceneWithBallAt(0.8)
    private val dugoutState = DugoutState(
        DugoutView(emptyList(), emptyList(), emptyList(), emptyList(), emptyList()), null, null,
    )

    @Test
    fun theClosingOfTheDugoutStillInTheQueueWhenTheEndIsAnnouncedShowsMatchOverAndNotTheActiveButton() = runTest {
        gate.enable()
        steps.send(MatchStep.Beat(HighlightBeat.Show.field("field", ScriptedSegments.viewAt(1))))
        steps.send(MatchStep.DugoutOpened(dugoutState))
        val playing = launch(UnconfinedTestDispatcher(testScheduler)) { player.play(steps) }
        assertThat(player.state.value).isInstanceOf(MatchScreenState.InDugout::class.java)

        player.announceMatchOver()
        val whileOpen = player.state.value
        steps.send(MatchStep.DugoutClosed)
        val afterClosing = player.state.value as MatchScreenState.Playing
        steps.close()
        playing.join()

        assertThat(whileOpen).isInstanceOf(MatchScreenState.InDugout::class.java)
        assertThat(afterClosing.dugoutRequest).isEqualTo(DugoutRequest.MATCH_OVER)
        assertThat(afterClosing.pitch).isEqualTo(ScriptedSegments.viewAt(1))
    }

    @Test
    fun theEndMarkedByTheEngineBeforeTheMainThreadAnnouncesItIsAlreadyShownByTheClosingOfTheDugout() = runTest {
        gate.enable()
        steps.send(MatchStep.Beat(HighlightBeat.Show.field("field", ScriptedSegments.viewAt(1))))
        steps.send(MatchStep.DugoutOpened(dugoutState))
        val playing = launch(UnconfinedTestDispatcher(testScheduler)) { player.play(steps) }

        gate.matchOver()
        steps.send(MatchStep.DugoutClosed)
        val afterClosing = player.state.value as MatchScreenState.Playing
        steps.close()
        playing.join()

        assertThat(afterClosing.dugoutRequest).isEqualTo(DugoutRequest.MATCH_OVER)
    }

    @Test
    fun aRequestIsIgnoredWhileTheDugoutIsOpenAndAfterTheEndOfTheMatch() = runTest {
        gate.enable()
        steps.send(MatchStep.Beat(HighlightBeat.Show.field("field", ScriptedSegments.viewAt(1))))
        val playing = launch(UnconfinedTestDispatcher(testScheduler)) { player.play(steps) }

        val requested = player.requestDugout()
        val requestedAgain = player.requestDugout()
        steps.send(MatchStep.DugoutOpened(dugoutState))
        val requestedInTheDugout = player.requestDugout()
        steps.send(MatchStep.DugoutClosed)
        player.announceMatchOver()
        val requestedAfterTheEnd = player.requestDugout()
        steps.close()
        playing.join()

        assertThat(requested).isTrue()
        assertThat(requestedAgain).isFalse()
        assertThat(requestedInTheDugout).isFalse()
        assertThat(requestedAfterTheEnd).isFalse()
        val state = player.state.value as MatchScreenState.Playing
        assertThat(state.dugoutRequest).isEqualTo(DugoutRequest.MATCH_OVER)
    }

    @Test
    fun withoutAControlledTeamTheRequestStaysUnavailableAndIsIgnored() = runTest {
        steps.send(MatchStep.Beat(HighlightBeat.Show.field("field", ScriptedSegments.viewAt(1))))
        val playing = launch(UnconfinedTestDispatcher(testScheduler)) { player.play(steps) }

        val requested = player.requestDugout()
        player.announceMatchOver()
        steps.close()
        playing.join()

        val state = player.state.value as MatchScreenState.Playing
        assertThat(requested).isFalse()
        assertThat(state.dugoutRequest).isEqualTo(DugoutRequest.UNAVAILABLE)
    }

    @Test
    fun theGateAcceptsCommandsOnlyBetweenTheOpeningShownAndTheResumeForwarded() {
        gate.enable()
        val beforeTheOpening = gate.acceptsCommands()

        gate.dugoutOpened()
        val whileOpen = gate.acceptsCommands()
        gate.closeCommands()
        val afterTheResume = gate.acceptsCommands()
        gate.dugoutOpened()
        val inTheNextOpening = gate.acceptsCommands()

        assertThat(beforeTheOpening).isFalse()
        assertThat(whileOpen).isTrue()
        assertThat(afterTheResume).isFalse()
        assertThat(inTheNextOpening).isTrue()
    }

    @Test
    fun aRequestMadeDuringAReplayOpensTheDugoutOnlyAfterTheFieldHasDisappeared() = runTest {
        gate.enable()
        steps.send(MatchStep.Beat(HighlightBeat.Show.field("field", ScriptedSegments.viewAt(1))))
        steps.send(MatchStep.Beat(HighlightBeat.FieldShown(openingScene)))
        steps.send(MatchStep.Beat(HighlightBeat.FieldMove(movedScene, Duration.ofMillis(500))))
        steps.send(MatchStep.Beat(HighlightBeat.FieldHidden()))
        steps.send(MatchStep.DugoutOpened(dugoutState))
        val playing = launch(UnconfinedTestDispatcher(testScheduler)) { player.play(steps) }

        val requested = player.requestDugout()
        val duringTheReplay = player.state.value as MatchScreenState.Playing
        testScheduler.advanceUntilIdle()
        val afterTheReplay = player.state.value
        steps.close()
        playing.join()

        assertThat(requested).isTrue()
        assertThat(duringTheReplay.field).isEqualTo(FieldFrame(movedScene, 500))
        assertThat(duringTheReplay.dugoutRequest).isEqualTo(DugoutRequest.REQUESTED)
        assertThat(afterTheReplay).isInstanceOf(MatchScreenState.InDugout::class.java)
        assertThat(testScheduler.currentTime).isEqualTo(500L)
    }

    @Test
    fun theFieldShownBeforeTheDugoutIsRestoredByTheClosingOfTheDugout() = runTest {
        gate.enable()
        steps.send(MatchStep.Beat(HighlightBeat.Show.field("field", ScriptedSegments.viewAt(1))))
        steps.send(MatchStep.Beat(HighlightBeat.FieldShown(openingScene)))
        steps.send(MatchStep.Beat(HighlightBeat.FieldMove(movedScene, Duration.ofMillis(300))))
        steps.send(MatchStep.DugoutOpened(dugoutState))
        val playing = launch(UnconfinedTestDispatcher(testScheduler)) { player.play(steps) }
        testScheduler.advanceUntilIdle()
        val whileOpen = player.state.value

        steps.send(MatchStep.DugoutClosed)
        val afterClosing = player.state.value as MatchScreenState.Playing
        steps.close()
        playing.join()

        assertThat(whileOpen).isInstanceOf(MatchScreenState.InDugout::class.java)
        assertThat(afterClosing.field).isEqualTo(FieldFrame(movedScene, 300))
    }
}
