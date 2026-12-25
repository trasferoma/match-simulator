package org.tasktelemetry.matchsimulator.android.match

import java.time.Duration
import java.util.concurrent.CancellationException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.locks.LockSupport
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import org.tasktelemetry.matchsimulator.android.ExampleTeams
import org.tasktelemetry.matchsimulator.android.selection.MatchEngineChoice
import org.tasktelemetry.matchsimulator.android.selection.MatchViewMode
import org.tasktelemetry.matchsimulator.dugout.DugoutView
import org.tasktelemetry.matchsimulator.dugout.RosterKind
import org.tasktelemetry.matchsimulator.dugout.RosterRow
import org.tasktelemetry.matchsimulator.engine.MatchSide
import org.tasktelemetry.matchsimulator.engine.team.PlayStyle
import org.tasktelemetry.matchsimulator.narration.highlights.HighlightsConfigReader
import org.tasktelemetry.matchsimulator.narration.topview.MotionSegment

@OptIn(ExperimentalCoroutinesApi::class)
@Timeout(180)
class MatchViewModelAgentsTest {

    private val main = StandardTestDispatcher()
    private val engineExecutor = Executors.newCachedThreadPool()
    private val engineDispatcher = engineExecutor.asCoroutineDispatcher()
    private val config = HighlightsConfigReader().readDefault()
    private val home = ExampleTeams.home()
    private val away = ExampleTeams.away()
    private val noHighlights = HighlightsGame { _, _, _, _, _, _ -> error("the highlights are not played in this test") }
    private val noFullMatch = FullMatchGame { _, _, _, _, _, _ -> error("the full match is not played in this test") }

    @BeforeEach
    fun installTheVirtualMainThread() {
        Dispatchers.setMain(main)
    }

    @AfterEach
    fun restoreTheMainThreadAndStopTheEngine() {
        Dispatchers.resetMain()
        engineExecutor.shutdownNow()
    }

    @Test
    fun theDugoutOpensOnRequestAndItsMovesShowWhenTheMatchResumes() = runTest(main) {
        val viewModel = MatchViewModel.standard()
        start(viewModel, MatchSide.HOME)
        watchUntil(viewModel) { it is MatchScreenState.Playing }
        viewModel.requestDugout()
        val opened = watchUntil(viewModel) { it is MatchScreenState.InDugout } as MatchScreenState.InDugout
        val (leaving, entering) = aSubstitutionIn(opened.dugout.view)

        viewModel.substitute(leaving.number, entering.number)
        val substituted = watchUntil(viewModel) { it is MatchScreenState.InDugout && it.dugout.lastReply != null }
        val chosenStyle = aStyleOtherThan(opened.pitch.setups().home().style())
        viewModel.changeStyle(chosenStyle)
        val restyled = watchUntil(viewModel) {
            it is MatchScreenState.InDugout && it.dugout.lastReply != (substituted as MatchScreenState.InDugout)
                .dugout.lastReply
        }
        viewModel.resume()
        watchUntil(viewModel) { entering.name in namesOnThePitch(viewModel) }
        val namesAfterResuming = namesOnThePitch(viewModel)
        val finished = watchToTheEnd(viewModel)

        assertThat((substituted as MatchScreenState.InDugout).dugout.lastReply!!.accepted).isTrue()
        assertThat((restyled as MatchScreenState.InDugout).dugout.lastReply!!.accepted).isTrue()
        assertThat(finished.pitch.setups().home().style()).isEqualTo(chosenStyle)
        assertThat(namesAfterResuming).contains(entering.name).doesNotContain(leaving.name)
        assertThat(finished.result.controlled).isTrue()
        assertThat(finished.result.summary.analysis()).isPresent
    }

    @Test
    fun withoutAGuidedTeamTheMatchIsOnlyWatchedUpToItsResult() = runTest(main) {
        val viewModel = MatchViewModel.standard()

        start(viewModel, null)
        val finished = watchToTheEnd(viewModel)

        assertThat(finished.result.controlled).isFalse()
        assertThat(finished.lines).isNotEmpty()
        assertThat(finished.pitch.score()).isEqualTo(finished.result.summary.fieldScore())
    }

    @Test
    fun theEngineWaitsForTheScreenAndLeavingTheMatchReleasesItsThread() = runTest(main) {
        val delivered = AtomicInteger()
        val engineStopped = CountDownLatch(1)
        val game = TopViewGame { _, _, _, _, listener, _ ->
            try {
                repeat(SEGMENTS_OF_THE_SCRIPT) { index ->
                    listener.segmentReady(longSegment(index))
                    delivered.incrementAndGet()
                }
                error("the screen never moved, so the script cannot be delivered")
            } catch (cancelled: CancellationException) {
                engineStopped.countDown()
                throw cancelled
            }
        }
        val viewModel = MatchViewModel(config, noHighlights, noFullMatch, noQuickMatch, engineDispatcher, game)

        start(viewModel, null)
        waitFor { delivered.get() >= SEGMENTS_AHEAD }
        main.scheduler.advanceUntilIdle()
        LockSupport.parkNanos(SETTLE_NANOS)
        val deliveredWhileTheScreenIsStill = delivered.get()
        viewModel.leaveMatch()

        assertThat(deliveredWhileTheScreenIsStill).isEqualTo(SEGMENTS_AHEAD)
        assertThat(engineStopped.await(SAFETY_TIMEOUT_SECONDS, TimeUnit.SECONDS)).isTrue()
    }

    private fun start(viewModel: MatchViewModel, controlledSide: MatchSide?) =
        viewModel.start(
            home,
            away,
            ReferenceMatch.SEED,
            controlledSide,
            MatchViewMode.FULL_MATCH,
            engine = MatchEngineChoice.AGENTS,
        )

    private fun TestScope.watchUntil(
        viewModel: MatchViewModel,
        reached: (MatchScreenState) -> Boolean,
    ): MatchScreenState {
        waitFor {
            advanceUntilIdle()
            val state = viewModel.state.value
            check(state !is MatchScreenState.Failed) { "the match failed: $state" }
            val found = reached(state)
            if (!found) {
                viewModel.motion.advance(ANY_WHOLE_SEGMENT_NANOS)
            }
            found
        }
        return viewModel.state.value
    }

    private fun TestScope.watchToTheEnd(viewModel: MatchViewModel): MatchScreenState.Finished {
        val finished = watchUntil(viewModel) { state ->
            if (state is MatchScreenState.InDugout) {
                viewModel.resume()
            }
            state is MatchScreenState.Finished
        }
        return finished as MatchScreenState.Finished
    }

    private fun waitFor(condition: () -> Boolean) {
        val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(SAFETY_TIMEOUT_SECONDS)
        while (!condition()) {
            check(System.nanoTime() < deadline) { "the condition was not reached within the safety timeout" }
            LockSupport.parkNanos(POLLING_NANOS)
        }
    }

    private fun longSegment(index: Int): MotionSegment {
        val from = ScriptedFrames.at(index * SEGMENT_SECONDS)
        val to = ScriptedFrames.at(index * SEGMENT_SECONDS + SEGMENT_SECONDS / 2)
        return MotionSegment(listOf(from, to), ScriptedSegments.viewAt(1), emptyList(), Duration.ZERO)
    }

    private fun aStyleOtherThan(current: PlayStyle): PlayStyle =
        if (current == PlayStyle.ATTACKING) PlayStyle.DEFENSIVE else PlayStyle.ATTACKING

    private fun aSubstitutionIn(view: DugoutView): Pair<RosterRow, RosterRow> {
        val onPitch = view.sections.first { it.kind == RosterKind.ON_PITCH }.rows
        val onBench = view.sections.first { it.kind == RosterKind.ON_BENCH }.rows
        val leaving = onPitch.drop(1).first { row -> onBench.any { it.role == row.role } }
        val entering = onBench.first { it.role == leaving.role }
        return leaving to entering
    }

    private fun namesOnThePitch(viewModel: MatchViewModel): List<String> {
        val picture = viewModel.motion.picture
        return (0 until picture.playerCount)
            .filter { picture.sideAt(it) == MatchSide.HOME }
            .map { picture.playerAt(it).name() }
    }

    private companion object {
        const val SEGMENTS_AHEAD = 2
        const val SEGMENTS_OF_THE_SCRIPT = 5
        const val SEGMENT_SECONDS = 100.0
        const val ANY_WHOLE_SEGMENT_NANOS = 3_600_000_000_000L
        const val SAFETY_TIMEOUT_SECONDS = 90L
        const val POLLING_NANOS = 200_000L
        const val SETTLE_NANOS = 200_000_000L
    }
}
