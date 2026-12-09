package org.tasktelemetry.matchsimulator.android.match

import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.tasktelemetry.matchsimulator.android.ExampleTeams
import org.tasktelemetry.matchsimulator.narration.highlights.HighlightsConfig
import org.tasktelemetry.matchsimulator.narration.highlights.HighlightsConfigReader
import org.tasktelemetry.matchsimulator.summary.MatchSummary

@OptIn(ExperimentalCoroutinesApi::class)
class MatchViewModelMatchOverTest {

    private val main = StandardTestDispatcher()
    private val config: HighlightsConfig = HighlightsConfigReader().readDefault()
    private val home = ExampleTeams.home()
    private val away = ExampleTeams.away()
    private val noFullMatch = FullMatchGame { _, _, _, _, _, _ -> error("the full match is not played in this test") }
    private val deliveries = CopyOnWriteArrayList<Delivery>()

    @BeforeEach
    fun installTheVirtualMainThread() {
        Dispatchers.setMain(main)
    }

    @AfterEach
    fun restoreTheMainThread() {
        Dispatchers.resetMain()
    }

    @Test
    fun theMatchOverIsDeliveredOnceWithTheSummaryAndTheSeedAndTheResultIsAlreadyShown() = runTest(main) {
        val summary = ReferenceMatch.played.summary
        val viewModel = MatchViewModel(config, scriptedGame(summary), noFullMatch, noQuickMatch, main)

        startAndRecord(viewModel, SEED)
        advanceUntilIdle()

        assertThat(deliveries).hasSize(1)
        val delivery = deliveries.single()
        assertThat(delivery.result.summary).isEqualTo(summary)
        assertThat(delivery.result.seed).isEqualTo(SEED)
        assertThat(delivery.stateWhenDelivered).isInstanceOf(MatchScreenState.Finished::class.java)
        assertThat((delivery.stateWhenDelivered as MatchScreenState.Finished).result).isEqualTo(delivery.result)
    }

    @Test
    fun withStepsStillInTheChannelWhenTheEngineEndsTheMatchOverIsNotDeliveredUntilTheLastStepIsShown() = runTest(main) {
        val engineFinished = AtomicBoolean(false)
        val game = scriptedGame(ReferenceMatch.played.summary, engineFinished)
        val viewModel = MatchViewModel(config, game, noFullMatch, noQuickMatch, main)
        val pauses = config.framePause().toMillis() + config.eventLinePause().toMillis() +
            config.afterGoalPause().toMillis()

        startAndRecord(viewModel, SEED)
        runCurrent()
        val whenTheEngineHasEnded = viewModel.state.value
        advanceTimeBy(pauses - 1)
        runCurrent()
        val justBeforeTheLastStep = viewModel.state.value
        val deliveredBeforeTheLastStep = deliveries.size
        advanceTimeBy(1)
        runCurrent()

        assertThat(engineFinished.get()).isTrue()
        assertThat(whenTheEngineHasEnded).isNotInstanceOf(MatchScreenState.Finished::class.java)
        assertThat(whenTheEngineHasEnded.lines).doesNotContain(ScriptedSegments.GOAL_TEXT)
        assertThat(justBeforeTheLastStep).isNotInstanceOf(MatchScreenState.Finished::class.java)
        assertThat(deliveredBeforeTheLastStep).isZero()
        assertThat(viewModel.state.value).isInstanceOf(MatchScreenState.Finished::class.java)
        assertThat(deliveries).hasSize(1)
    }

    @Test
    fun leavingTheMatchAfterTheEngineEndedButBeforeTheResultIsShownDeliversNothing() = runTest(main) {
        val engineFinished = AtomicBoolean(false)
        val game = scriptedGame(ReferenceMatch.played.summary, engineFinished)
        val viewModel = MatchViewModel(config, game, noFullMatch, noQuickMatch, main)

        startAndRecord(viewModel, SEED)
        runCurrent()
        viewModel.leaveMatch()
        advanceTimeBy(LONG_WAIT_MILLIS)
        advanceUntilIdle()

        assertThat(engineFinished.get()).isTrue()
        assertThat(viewModel.state.value).isNotInstanceOf(MatchScreenState.Finished::class.java)
        assertThat(deliveries).isEmpty()
    }

    @Test
    fun anEngineThatFailsAfterWritingStepsDeliversNothingAndShowsTheFailure() = runTest(main) {
        val failingGame = HighlightsGame { _, _, _, _, listener, _ ->
            listener.segmentNarrated(ScriptedSegments.frameAt(1))
            listener.segmentNarrated(ScriptedSegments.stopWithAGoal())
            throw IllegalStateException("the engine broke")
        }
        val viewModel = MatchViewModel(config, failingGame, noFullMatch, noQuickMatch, main)

        startAndRecord(viewModel, SEED)
        advanceUntilIdle()

        assertThat(viewModel.state.value).isInstanceOf(MatchScreenState.Failed::class.java)
        assertThat(deliveries).isEmpty()
    }

    private fun startAndRecord(viewModel: MatchViewModel, seed: Long) {
        viewModel.start(home, away, seed, onMatchOver = { result -> record(viewModel, result) })
    }

    private fun record(viewModel: MatchViewModel, result: MatchResult) {
        val delivery = Delivery(result, viewModel.state.value)
        deliveries.add(delivery)
    }

    private fun scriptedGame(summary: MatchSummary, engineFinished: AtomicBoolean = AtomicBoolean(false)) =
        HighlightsGame { _, _, _, _, listener, _ ->
            listener.segmentNarrated(ScriptedSegments.frameAt(1))
            listener.segmentNarrated(ScriptedSegments.stopWithAGoal())
            listener.chronicleFinished()
            engineFinished.set(true)
            summary
        }

    private class Delivery(val result: MatchResult, val stateWhenDelivered: MatchScreenState)

    private companion object {
        const val SEED = 7L
        const val LONG_WAIT_MILLIS = 600_000L
    }
}
