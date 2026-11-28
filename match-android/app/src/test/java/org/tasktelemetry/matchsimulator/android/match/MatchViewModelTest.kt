package org.tasktelemetry.matchsimulator.android.match

import java.util.concurrent.CancellationException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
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
import org.tasktelemetry.matchsimulator.coach.Coach
import org.tasktelemetry.matchsimulator.coach.MatchMoment
import org.tasktelemetry.matchsimulator.coach.squad.Squad
import org.tasktelemetry.matchsimulator.engine.MatchSide
import org.tasktelemetry.matchsimulator.engine.event.MatchEvent
import org.tasktelemetry.matchsimulator.engine.event.MatchTime
import org.tasktelemetry.matchsimulator.engine.intervention.Intervention
import org.tasktelemetry.matchsimulator.engine.state.MatchPeriod
import org.tasktelemetry.matchsimulator.engine.state.Score
import org.tasktelemetry.matchsimulator.live.MatchPreparation
import org.tasktelemetry.matchsimulator.narration.highlights.HighlightsConfig
import org.tasktelemetry.matchsimulator.narration.highlights.HighlightsConfigReader
import org.tasktelemetry.matchsimulator.narration.highlights.HighlightsListener
import org.tasktelemetry.matchsimulator.narration.highlights.LiveHighlightsMatch
import org.tasktelemetry.matchsimulator.summary.MatchSummary
import org.tasktelemetry.matchsimulator.summary.Suspension

@OptIn(ExperimentalCoroutinesApi::class)
class MatchViewModelTest {

    private val main = StandardTestDispatcher()
    private val config: HighlightsConfig = HighlightsConfigReader().readDefault()
    private val home = ExampleTeams.home()
    private val away = ExampleTeams.away()

    @BeforeEach
    fun installTheVirtualMainThread() {
        Dispatchers.setMain(main)
    }

    @AfterEach
    fun restoreTheMainThread() {
        Dispatchers.resetMain()
    }

    @Test
    fun withSeed42TheToldLinesEqualTheCommandLineStops() = runTest(main) {
        val viewModel = MatchViewModel.standard()

        viewModel.start(home, away, ReferenceMatch.SEED)
        val finished = viewModel.state.first { it is MatchScreenState.Finished }

        val expected = ReferenceMatch.played.toldLines
        assertThat(expected).isNotEmpty()
        assertThat(finished.lines).isEqualTo(expected)
        assertThat(finished.lines.take(3)).containsExactly(
            "0' L'arbitro dà il via alla partita.",
            "4' Lorenzo Fabbri (Sporting Collina) calcia, parata normale di Marco Bianchi (Atletico Mare).",
            "7' Fabio Longo (Atletico Mare) ferma duramente Vincenzo Basile (Sporting Collina).",
        )
        val result = (finished as MatchScreenState.Finished).result
        assertThat(result.summary.officialScore()).isEqualTo(Score(4, 1))
        assertThat(home.name()).isEqualTo("Atletico Mare")
        assertThat(away.name()).isEqualTo("Sporting Collina")
    }

    @Test
    fun theResultShowsTheOfficialScoreAndTheSeedOfTheMatchThatWasPlayed() = runTest(main) {
        val viewModel = MatchViewModel.standard()

        viewModel.start(home, away, ReferenceMatch.SEED)
        val finished = viewModel.state.first { it is MatchScreenState.Finished } as MatchScreenState.Finished

        val played = ReferenceMatch.played.summary
        assertThat(finished.result.summary).isEqualTo(played)
        assertThat(finished.result.summary.isSuspended).isFalse()
        assertThat(finished.result.seed).isEqualTo(ReferenceMatch.SEED)
    }

    @Test
    fun aSuspendedMatchCarriesTheOfficialScoreAndTheFieldScoreInItsResult() = runTest(main) {
        val suspended = suspendedSummary()
        val viewModel = MatchViewModel(config, scriptedGame(suspended), main)

        viewModel.start(home, away, 7L)
        advanceUntilIdle()

        val finished = viewModel.state.value as MatchScreenState.Finished
        assertThat(finished.result.summary.isSuspended).isTrue()
        assertThat(finished.result.summary.officialScore()).isEqualTo(Score(0, 3))
        assertThat(finished.result.summary.fieldScore()).isEqualTo(suspended.fieldScore())
        assertThat(finished.result.seed).isEqualTo(7L)
    }

    @Test
    fun theResultAppearsOnlyAfterThePauseThatFollowsALastMinuteGoal() = runTest(main) {
        val viewModel = MatchViewModel(config, scriptedGame(ReferenceMatch.played.summary), main)
        val pauses = config.framePause().toMillis() + config.eventLinePause().toMillis() +
            config.afterGoalPause().toMillis()

        viewModel.start(home, away, ReferenceMatch.SEED)
        runCurrent()
        advanceTimeBy(pauses - 1)
        runCurrent()
        val justBeforeTheEndOfThePause = viewModel.state.value

        advanceTimeBy(1)
        runCurrent()
        val afterThePause = viewModel.state.value

        assertThat(justBeforeTheEndOfThePause).isInstanceOf(MatchScreenState.Playing::class.java)
        assertThat(justBeforeTheEndOfThePause.lines).containsExactly(ScriptedSegments.GOAL_TEXT)
        assertThat(afterThePause).isInstanceOf(MatchScreenState.Finished::class.java)
        assertThat(afterThePause.lines).containsExactly(ScriptedSegments.GOAL_TEXT)
    }

    @Test
    fun leavingTheMatchStopsTheEngineAndClosesTheCoaches() {
        val coachDecided = CountDownLatch(1)
        val coachesClosed = CountDownLatch(1)
        val engineStopped = CountDownLatch(1)
        val engineStoppedBy = AtomicReference<Throwable>()
        val recordingGame = HighlightsGame { homeSquad, awaySquad, seed, listener, control ->
            val game = gameWithRecordingCoach(coachDecided, coachesClosed)
            try {
                game.play(homeSquad, awaySquad, seed, listener, control)
            } catch (stopped: CancellationException) {
                engineStoppedBy.set(stopped)
                engineStopped.countDown()
                throw stopped
            }
        }
        val viewModel = MatchViewModel(config, recordingGame, Dispatchers.Default)

        viewModel.start(home, away, ReferenceMatch.SEED)
        assertThat(coachDecided.await(SAFETY_TIMEOUT_SECONDS, TimeUnit.SECONDS)).isTrue()
        viewModel.leaveMatch()

        assertThat(engineStopped.await(SAFETY_TIMEOUT_SECONDS, TimeUnit.SECONDS)).isTrue()
        assertThat(coachesClosed.await(SAFETY_TIMEOUT_SECONDS, TimeUnit.SECONDS)).isTrue()
        assertThat(engineStoppedBy.get()).isInstanceOf(CancellationException::class.java)
        main.scheduler.advanceUntilIdle()
        assertThat(viewModel.state.value).isEqualTo(MatchScreenState.Starting)
    }

    @Test
    fun aFailureOfTheGameShowsTheFailedStateWithTheErrorAndItsDeepestCauseInsteadOfCrashing() = runTest(main) {
        val failingGame = HighlightsGame { _, _, _, _, _ ->
            throw IllegalStateException("the match cannot be prepared", IllegalArgumentException("no goalkeeper"))
        }
        val viewModel = MatchViewModel(config, failingGame, main)

        viewModel.start(home, away, 7L)
        advanceUntilIdle()

        val failed = viewModel.state.value as MatchScreenState.Failed
        assertThat(failed.failure.error)
            .isEqualTo(ErrorSummary(IllegalStateException::class.java.name, "the match cannot be prepared"))
        assertThat(failed.failure.rootCause)
            .isEqualTo(ErrorSummary(IllegalArgumentException::class.java.name, "no goalkeeper"))
    }

    private fun scriptedGame(summary: MatchSummary) = HighlightsGame { _, _, _, listener, _ ->
        listener.segmentNarrated(ScriptedSegments.frameAt(1))
        listener.segmentNarrated(ScriptedSegments.stopWithAGoal())
        listener.chronicleFinished()
        summary
    }

    private fun suspendedSummary(): MatchSummary {
        val played = ReferenceMatch.played.summary
        val time = MatchTime(MatchPeriod.SECOND_HALF, 0)
        val suspension = Suspension(MatchSide.HOME, Score(0, 3), time)
        return MatchSummary(played.goals(), played.home(), played.away(), suspension)
    }

    private fun gameWithRecordingCoach(coachDecided: CountDownLatch, coachesClosed: CountDownLatch): HighlightsGame {
        val preparation = MatchPreparation.standard()
        val prepare = { homeSquad: Squad, awaySquad: Squad ->
            val prepared = preparation.prepare(homeSquad, awaySquad)
            val realCoach = prepared.coaches().home()
            val recordingCoach = RecordingCoach(realCoach, coachDecided, coachesClosed)
            prepared.withCoach(MatchSide.HOME, recordingCoach)
        }
        val match = LiveHighlightsMatch.standard(config)
        return LiveHighlightsGame(prepare, preparation::handControlTo, match)
    }

    private class RecordingCoach(
        private val real: Coach,
        private val coachDecided: CountDownLatch,
        private val coachesClosed: CountDownLatch,
    ) : Coach by real {

        override fun decide(newEvents: List<MatchEvent>, moment: MatchMoment): List<Intervention> {
            coachDecided.countDown()
            return real.decide(newEvents, moment)
        }

        override fun close() {
            real.close()
            coachesClosed.countDown()
        }
    }

    private companion object {
        const val SAFETY_TIMEOUT_SECONDS = 60L
    }
}
