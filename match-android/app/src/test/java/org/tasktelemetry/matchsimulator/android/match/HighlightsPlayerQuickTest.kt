package org.tasktelemetry.matchsimulator.android.match

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.tasktelemetry.matchsimulator.android.dugout.DugoutGate
import org.tasktelemetry.matchsimulator.android.dugout.DugoutRequest
import org.tasktelemetry.matchsimulator.android.dugout.DugoutState
import org.tasktelemetry.matchsimulator.dugout.DugoutView
import org.tasktelemetry.matchsimulator.narration.quick.QuickChronicle
import org.tasktelemetry.matchsimulator.narration.quick.QuickStop
import org.tasktelemetry.matchsimulator.narration.quick.QuickStopReason
import org.tasktelemetry.matchsimulator.summary.MatchSummary

@OptIn(ExperimentalCoroutinesApi::class)
class HighlightsPlayerQuickTest {

    private val gate = DugoutGate()
    private val player = HighlightsPlayer(gate)
    private val steps = Channel<MatchStep>(Channel.UNLIMITED)
    private val firstView = ScriptedSegments.viewAt(1)
    private val secondView = ScriptedSegments.viewAt(2)
    private val scoredView = ScriptedSegments.viewWithScore(1, 0)
    private val goalStop = QuickStop(QuickStopReason.GOAL, "Gol", firstView, listOf("Gol del Casa"))
    private val halfTimeStop = QuickStop(QuickStopReason.HALF_TIME, "Fine del primo tempo", secondView, listOf("Riposo"))
    private val dugoutState = DugoutState(
        DugoutView(emptyList(), emptyList(), emptyList(), emptyList(), emptyList()), null, null,
    )

    @Test
    fun theFirstStopMovesTheScreenFromStartingToAtStopWithTheBoardTheTitleAndTheLinesOfTheStop() = runTest {
        val playing = playTheSteps()

        steps.send(MatchStep.Stopped(goalStop))
        val atStop = player.state.value
        steps.close()
        playing.join()

        assertThat(atStop).isEqualTo(MatchScreenState.AtStop(firstView, listOf("Gol del Casa"), "Gol"))
    }

    @Test
    fun aLaterStopAddsItsLinesToThoseOfThePreviousStops() = runTest {
        gate.enable()
        val playing = playTheSteps()
        steps.send(MatchStep.Stopped(goalStop))
        player.leaveStop()

        steps.send(MatchStep.Stopped(halfTimeStop))
        val atSecondStop = player.state.value
        steps.close()
        playing.join()

        val expected = MatchScreenState.AtStop(secondView, listOf("Gol del Casa", "Riposo"), "Fine del primo tempo")
        assertThat(atSecondStop).isEqualTo(expected)
    }

    @Test
    fun continuingMovesTheScreenBackToPlayingWithTheSameBoardAndLinesAndTheRequestOfTheGate() = runTest {
        gate.enable()
        val playing = playTheSteps()
        steps.send(MatchStep.Stopped(goalStop))

        val left = player.leaveStop()
        val afterContinue = player.state.value
        steps.close()
        playing.join()

        assertThat(left).isTrue()
        assertThat(afterContinue)
            .isEqualTo(MatchScreenState.Playing(firstView, listOf("Gol del Casa"), DugoutRequest.AVAILABLE))
    }

    @Test
    fun leavingTheStopForTheDugoutRaisesTheRequestOfTheGateSoThePlayingStateShowsItAsRequested() = runTest {
        gate.enable()
        val playing = playTheSteps()
        steps.send(MatchStep.Stopped(goalStop))

        val left = player.leaveStopForDugout()
        val afterDugoutChoice = player.state.value as MatchScreenState.Playing
        val requestedAgain = player.requestDugout()
        steps.close()
        playing.join()

        assertThat(left).isTrue()
        assertThat(afterDugoutChoice.dugoutRequest).isEqualTo(DugoutRequest.REQUESTED)
        assertThat(afterDugoutChoice.pitch).isEqualTo(firstView)
        assertThat(afterDugoutChoice.lines).containsExactly("Gol del Casa")
        assertThat(requestedAgain).isFalse()
    }

    @Test
    fun leavingTheStopDoesNothingWhenTheScreenIsNotAtAStop() = runTest {
        gate.enable()
        val playing = playTheSteps()
        val whileStarting = player.state.value

        val continued = player.leaveStop()
        val openedTheDugout = player.leaveStopForDugout()
        steps.close()
        playing.join()

        assertThat(continued).isFalse()
        assertThat(openedTheDugout).isFalse()
        assertThat(player.state.value).isEqualTo(whileStarting)
    }

    @Test
    fun theChronicleCaughtUpWhilePlayingUpdatesTheBoardAndAddsTheLines() = runTest {
        gate.enable()
        val playing = playTheSteps()
        steps.send(MatchStep.Stopped(goalStop))
        player.leaveStopForDugout()

        steps.send(MatchStep.Chronicle(QuickChronicle(scoredView, listOf("Rigore!"))))
        val updated = player.state.value as MatchScreenState.Playing
        steps.close()
        playing.join()

        assertThat(updated.pitch).isEqualTo(scoredView)
        assertThat(updated.lines).containsExactly("Gol del Casa", "Rigore!")
        assertThat(updated.dugoutRequest).isEqualTo(DugoutRequest.REQUESTED)
    }

    @Test
    fun theDugoutOpenedAfterAStopAndAChronicleWithAGoalShowsTheScoreAndTheLinesWithTheGoalAlreadyInside() = runTest {
        gate.enable()
        val playing = playTheSteps()
        steps.send(MatchStep.Stopped(goalStop))
        player.leaveStopForDugout()
        steps.send(MatchStep.Chronicle(QuickChronicle(scoredView, listOf("Rigore trasformato"))))

        steps.send(MatchStep.DugoutOpened(dugoutState))
        val inDugout = player.state.value as MatchScreenState.InDugout
        steps.close()
        playing.join()

        assertThat(inDugout.pitch.score().home()).isEqualTo(1)
        assertThat(inDugout.pitch).isEqualTo(scoredView)
        assertThat(inDugout.lines).containsExactly("Gol del Casa", "Rigore trasformato")
        assertThat(inDugout.dugout).isEqualTo(dugoutState)
    }

    @Test
    fun closingTheDugoutOpenedFromAStopMovesTheScreenBackToPlaying() = runTest {
        gate.enable()
        val playing = playTheSteps()
        steps.send(MatchStep.Stopped(goalStop))
        player.leaveStopForDugout()
        steps.send(MatchStep.DugoutOpened(dugoutState))

        steps.send(MatchStep.DugoutClosed)
        val afterClosing = player.state.value as MatchScreenState.Playing
        steps.close()
        playing.join()

        assertThat(afterClosing.pitch).isEqualTo(firstView)
        assertThat(afterClosing.lines).containsExactly("Gol del Casa")
        assertThat(afterClosing.dugoutRequest).isEqualTo(DugoutRequest.AVAILABLE)
    }

    @Test
    fun theResultCanBeShownFromAStop() = runTest {
        gate.enable()
        val playing = playTheSteps()
        steps.send(MatchStep.Stopped(goalStop))
        val result = MatchResult(summaryOfAnyMatch, SEED, true)

        player.showResult(result)
        val fromTheStop = player.state.value
        steps.close()
        playing.join()

        assertThat(fromTheStop).isEqualTo(MatchScreenState.Finished(firstView, listOf("Gol del Casa"), result))
    }

    @Test
    fun theResultShownAfterContinuingKeepsTheBoardAndTheLinesOfTheLastStop() = runTest {
        gate.enable()
        val playing = playTheSteps()
        steps.send(MatchStep.Stopped(goalStop))
        player.leaveStop()
        val result = MatchResult(summaryOfAnyMatch, SEED, true)

        player.showResult(result)
        val finished = player.state.value
        steps.close()
        playing.join()

        assertThat(finished).isEqualTo(MatchScreenState.Finished(firstView, listOf("Gol del Casa"), result))
    }

    private fun TestScope.playTheSteps() =
        launch(UnconfinedTestDispatcher(testScheduler)) { player.play(steps) }

    private companion object {

        const val SEED = 7L
        val summaryOfAnyMatch: MatchSummary = ReferenceMatch.played.summary
    }
}
