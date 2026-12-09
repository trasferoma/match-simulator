package org.tasktelemetry.matchsimulator.android.match

import java.util.concurrent.CountDownLatch
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import java.util.function.BooleanSupplier
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.tasktelemetry.matchsimulator.android.ExampleTeams
import org.tasktelemetry.matchsimulator.android.dugout.DugoutRequest
import org.tasktelemetry.matchsimulator.android.dugout.HumanControl
import org.tasktelemetry.matchsimulator.android.selection.MatchSelections
import org.tasktelemetry.matchsimulator.android.selection.MatchViewMode
import org.tasktelemetry.matchsimulator.coach.squad.Squad
import org.tasktelemetry.matchsimulator.engine.MatchSide
import org.tasktelemetry.matchsimulator.narration.highlights.HighlightsConfigReader
import org.tasktelemetry.matchsimulator.narration.quick.QuickDecision
import org.tasktelemetry.matchsimulator.narration.quick.QuickStop
import org.tasktelemetry.matchsimulator.narration.quick.QuickStopListener
import org.tasktelemetry.matchsimulator.narration.quick.QuickStopReason
import org.tasktelemetry.matchsimulator.summary.MatchSummary

@OptIn(ExperimentalCoroutinesApi::class)
class MatchViewModelQuickTest {

    private val main = StandardTestDispatcher()
    private val config = HighlightsConfigReader().readDefault()
    private val home = ExampleTeams.home()
    private val away = ExampleTeams.away()
    private val engineExecutor: ExecutorService = Executors.newCachedThreadPool()
    private val engineDispatcher = engineExecutor.asCoroutineDispatcher()
    private val noHighlights = HighlightsGame { _, _, _, _, _, _ -> error("the highlights are not played in this test") }
    private val noFullMatch = FullMatchGame { _, _, _, _, _, _ -> error("the full match is not played in this test") }
    private val stop = QuickStop(QuickStopReason.GOAL, "Gol", ScriptedSegments.viewAt(1), listOf("Gol del Casa"))

    @BeforeEach
    fun installTheVirtualMainThread() {
        Dispatchers.setMain(main)
    }

    @AfterEach
    fun restoreTheMainThreadAndStopTheEngineThreads() {
        Dispatchers.resetMain()
        engineExecutor.shutdownNow()
    }

    @Test
    fun theDugoutChosenAtAStopRaisesThePauseRequestBeforeTheEngineReceivesTheAnswer() = runTest(main) {
        val game = StoppingOnceGame(stop)
        val viewModel = viewModelPlaying(game)

        viewModel.start(home, away, SEED, MatchSide.HOME, MatchViewMode.QUICK)
        viewModel.state.first { it is MatchScreenState.AtStop }
        viewModel.openDugoutFromStop()
        val afterTheChoice = viewModel.state.first { it is MatchScreenState.Playing } as MatchScreenState.Playing
        viewModel.state.first { it is MatchScreenState.Finished }

        assertThat(game.decision.get()).isEqualTo(QuickDecision.OPEN_DUGOUT)
        assertThat(game.pendingAtTheStop.get()).isFalse()
        assertThat(game.pendingWhenTheAnswerArrived.get()).isTrue()
        assertThat(afterTheChoice.dugoutRequest).isEqualTo(DugoutRequest.REQUESTED)
    }

    @Test
    fun continuingAtAStopAnswersContinueLeavesThePauseRequestDownAndEndsInTheResult() = runTest(main) {
        val game = StoppingOnceGame(stop)
        val viewModel = viewModelPlaying(game)

        viewModel.start(home, away, SEED, MatchSide.HOME, MatchViewMode.QUICK)
        val atStop = viewModel.state.first { it is MatchScreenState.AtStop } as MatchScreenState.AtStop
        viewModel.continueMatch()
        val finished = viewModel.state.first { it is MatchScreenState.Finished } as MatchScreenState.Finished

        assertThat(atStop.title).isEqualTo("Gol")
        assertThat(atStop.lines).containsExactly("Gol del Casa")
        assertThat(game.decision.get()).isEqualTo(QuickDecision.CONTINUE)
        assertThat(game.pendingWhenTheAnswerArrived.get()).isFalse()
        assertThat(finished.result.controlled).isTrue()
        assertThat(finished.lines).containsExactly("Gol del Casa")
    }

    @Test
    fun answersWithoutAStopAreIgnoredAndEachStopIsAnsweredOnlyOnce() = runTest(main) {
        val game = StoppingOnceGame(stop)
        val viewModel = viewModelPlaying(game)

        viewModel.start(home, away, SEED, MatchSide.HOME, MatchViewMode.QUICK)
        viewModel.continueMatch()
        viewModel.openDugoutFromStop()
        viewModel.state.first { it is MatchScreenState.AtStop }
        viewModel.continueMatch()
        viewModel.continueMatch()
        viewModel.state.first { it is MatchScreenState.Finished }

        assertThat(game.decision.get()).isEqualTo(QuickDecision.CONTINUE)
        assertThat(game.pendingWhenTheAnswerArrived.get()).isFalse()
    }

    @Test
    fun leavingTheMatchAtAStopUnblocksTheWaitingEngine() = runTest(main) {
        val game = StoppingOnceGame(stop)
        val viewModel = viewModelPlaying(game)

        viewModel.start(home, away, SEED, MatchSide.HOME, MatchViewMode.QUICK)
        viewModel.state.first { it is MatchScreenState.AtStop }
        viewModel.leaveMatch()

        assertThat(game.returned.await(SAFETY_TIMEOUT_SECONDS, TimeUnit.SECONDS)).isTrue()
        assertThat(game.decision.get()).isNull()
    }

    @Test
    fun theQuickModeWithoutAControlledTeamEndsInTheFailedState() = runTest(main) {
        val viewModel = MatchViewModel(config, noHighlights, noFullMatch, StoppingOnceGame(stop), main)

        viewModel.start(home, away, SEED, null, MatchViewMode.QUICK)
        advanceUntilIdle()

        val failed = viewModel.state.value as MatchScreenState.Failed
        assertThat(failed.failure.error.type).isEqualTo(IllegalArgumentException::class.java.name)
    }

    private fun viewModelPlaying(game: QuickMatchGame) =
        MatchViewModel(config, noHighlights, noFullMatch, game, engineDispatcher)

    private class StoppingOnceGame(private val stop: QuickStop) : QuickMatchGame {

        val pendingAtTheStop = AtomicReference<Boolean>()
        val pendingWhenTheAnswerArrived = AtomicReference<Boolean>()
        val decision = AtomicReference<QuickDecision>()
        val returned = CountDownLatch(1)

        override fun play(
            home: Squad,
            away: Squad,
            seed: Long,
            selections: MatchSelections,
            listener: QuickStopListener,
            control: HumanControl,
            dugoutPending: BooleanSupplier,
        ): MatchSummary {
            try {
                pendingAtTheStop.set(dugoutPending.asBoolean)
                val answer = listener.stopped(stop)
                decision.set(answer)
                pendingWhenTheAnswerArrived.set(dugoutPending.asBoolean)
                return ReferenceMatch.played.summary
            } finally {
                returned.countDown()
            }
        }
    }

    private companion object {

        const val SEED = 7L
        const val SAFETY_TIMEOUT_SECONDS = 10L
    }
}
