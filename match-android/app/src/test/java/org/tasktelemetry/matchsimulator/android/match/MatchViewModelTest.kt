package org.tasktelemetry.matchsimulator.android.match

import java.util.concurrent.CancellationException
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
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
import org.tasktelemetry.matchsimulator.android.NaturalLineups
import org.tasktelemetry.matchsimulator.android.selection.MatchSelections
import org.tasktelemetry.matchsimulator.android.selection.MatchViewMode
import org.tasktelemetry.matchsimulator.coach.Coach
import org.tasktelemetry.matchsimulator.coach.MatchMoment
import org.tasktelemetry.matchsimulator.coach.lineup.SideSelection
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
    private val noFullMatch = FullMatchGame { _, _, _, _, _, _ -> error("the full match is not played in this test") }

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
            "6' Michele Caruso (Utopia Titans) intercetta il passaggio e recupera palla.",
            "6' Riccardo Mancini (Utopia Titans) crossa in area e la palla arriva in mezzo.",
        )
        val result = (finished as MatchScreenState.Finished).result
        assertThat(result.summary.officialScore()).isEqualTo(Score(2, 1))
        assertThat(home.name()).isEqualTo("Lilliput Dragons")
        assertThat(away.name()).isEqualTo("Utopia Titans")
    }

    @Test
    fun inHighlightsModeEveryReplayShowsTheFieldOnceAndHidesItAgainAndTheLinesStayTheSame() = runTest(main) {
        val viewModel = MatchViewModel.standard()
        val recording = recordFieldsOf(viewModel, this)

        viewModel.start(home, away, ReferenceMatch.SEED, null, MatchViewMode.HIGHLIGHTS)
        val finished = viewModel.state.first { it is MatchScreenState.Finished }
        recording.cancel()

        val fieldPresence = recording.fields.map { it != null }
        val shown = fieldPresence.zipWithNext().count { (before, after) -> !before && after }
        val hidden = fieldPresence.zipWithNext().count { (before, after) -> before && !after }
        assertThat(finished.lines).isEqualTo(ReferenceMatch.played.toldLines)
        assertThat(shown).isGreaterThanOrEqualTo(1)
        assertThat(hidden).isEqualTo(shown)
        assertThat(recording.fields.last()).isNull()
    }

    @Test
    fun inFullMatchModeTheFinalScoreboardEqualsTheSummaryAndTheFieldIsNeverHidden() = runTest(main) {
        val viewModel = MatchViewModel.standard()
        val recording = recordFieldsOf(viewModel, this)

        viewModel.start(home, away, ReferenceMatch.SEED, null, MatchViewMode.FULL_MATCH)
        val finished = viewModel.state.first { it is MatchScreenState.Finished } as MatchScreenState.Finished
        recording.cancel()

        assertThat(finished.pitch.score()).isEqualTo(finished.result.summary.fieldScore())
        assertThat(finished.result.summary).isEqualTo(ReferenceMatch.played.summary)
        assertThat(recording.fields).isNotEmpty()
        assertThat(recording.fields).doesNotContainNull()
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
        val viewModel = MatchViewModel(config, scriptedGame(suspended), noFullMatch, main)

        viewModel.start(home, away, 7L)
        advanceUntilIdle()

        val finished = viewModel.state.value as MatchScreenState.Finished
        assertThat(finished.result.summary.isSuspended).isTrue()
        assertThat(finished.result.summary.officialScore()).isEqualTo(Score(0, 3))
        assertThat(finished.result.summary.fieldScore()).isEqualTo(suspended.fieldScore())
        assertThat(finished.result.seed).isEqualTo(7L)
    }

    @Test
    fun theSelectionsOfTheStartReachTheGameAndWithoutOnesTheyAreFree() = runTest(main) {
        val received = CopyOnWriteArrayList<MatchSelections>()
        val recordingGame = HighlightsGame { _, _, _, selections, listener, _ ->
            received.add(selections)
            listener.chronicleFinished()
            ReferenceMatch.played.summary
        }
        val chosen = MatchSelections(SideSelection.of(listOf(home.players().first())), SideSelection.free())
        val withSelections = MatchViewModel(config, recordingGame, noFullMatch, main)
        val withoutSelections = MatchViewModel(config, recordingGame, noFullMatch, main)

        withSelections.start(home, away, 7L, selections = chosen)
        advanceUntilIdle()
        withoutSelections.start(home, away, 7L)
        advanceUntilIdle()

        assertThat(received).containsExactly(chosen, MatchSelections.free())
    }

    @Test
    fun theSelectionsOfTheLiveGameReachThePreparationOfTheMatch() = runTest(main) {
        val prepared = CopyOnWriteArrayList<Pair<SideSelection, SideSelection>>()
        val preparation = MatchPreparation.standard()
        val prepare = { homeSquad: Squad, awaySquad: Squad, homeSide: SideSelection, awaySide: SideSelection ->
            prepared.add(homeSide to awaySide)
            preparation.prepare(homeSquad, awaySquad, homeSide, awaySide)
        }
        val game = LiveHighlightsGame(prepare, preparation::handControlTo, LiveHighlightsMatch.standard(config))
        val viewModel = MatchViewModel(config, game, noFullMatch, Dispatchers.Default)
        val homeLineup = SideSelection.chosen(emptyList(), NaturalLineups.draftFor(home))
        val chosen = MatchSelections(homeLineup, SideSelection.free())

        viewModel.start(home, away, ReferenceMatch.SEED, selections = chosen)
        viewModel.state.first { it is MatchScreenState.Finished }

        assertThat(prepared).containsExactly(chosen.home to chosen.away)
    }

    @Test
    fun theSelectionOfTheGuidedAwaySideReachesThePreparationOnTheAwaySide() = runTest(main) {
        val prepared = CopyOnWriteArrayList<Pair<SideSelection, SideSelection>>()
        val preparation = MatchPreparation.standard()
        val prepare = { homeSquad: Squad, awaySquad: Squad, homeSide: SideSelection, awaySide: SideSelection ->
            prepared.add(homeSide to awaySide)
            preparation.prepare(homeSquad, awaySquad, homeSide, awaySide)
        }
        val game = LiveHighlightsGame(prepare, preparation::handControlTo, LiveHighlightsMatch.standard(config))
        val viewModel = MatchViewModel(config, game, noFullMatch, Dispatchers.Default)
        val awayLineup = SideSelection.chosen(emptyList(), NaturalLineups.draftFor(away))
        val chosen = MatchSelections(SideSelection.free(), awayLineup)

        viewModel.start(home, away, ReferenceMatch.SEED, selections = chosen)
        viewModel.state.first { it is MatchScreenState.Finished }

        assertThat(prepared).containsExactly(SideSelection.free() to awayLineup)
    }

    @Test
    fun theResultAppearsOnlyAfterThePauseThatFollowsALastMinuteGoal() = runTest(main) {
        val viewModel = MatchViewModel(config, scriptedGame(ReferenceMatch.played.summary), noFullMatch, main)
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
        val recordingGame = HighlightsGame { homeSquad, awaySquad, seed, selections, listener, control ->
            val game = gameWithRecordingCoach(coachDecided, coachesClosed)
            try {
                game.play(homeSquad, awaySquad, seed, selections, listener, control)
            } catch (stopped: CancellationException) {
                engineStoppedBy.set(stopped)
                engineStopped.countDown()
                throw stopped
            }
        }
        val viewModel = MatchViewModel(config, recordingGame, noFullMatch, Dispatchers.Default)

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
        val failingGame = HighlightsGame { _, _, _, _, _, _ ->
            throw IllegalStateException("the match cannot be prepared", IllegalArgumentException("no goalkeeper"))
        }
        val viewModel = MatchViewModel(config, failingGame, noFullMatch, main)

        viewModel.start(home, away, 7L)
        advanceUntilIdle()

        val failed = viewModel.state.value as MatchScreenState.Failed
        assertThat(failed.failure.error)
            .isEqualTo(ErrorSummary(IllegalStateException::class.java.name, "the match cannot be prepared"))
        assertThat(failed.failure.rootCause)
            .isEqualTo(ErrorSummary(IllegalArgumentException::class.java.name, "no goalkeeper"))
    }

    @Test
    fun theInstantModeIsNeverShownAndEndsInTheFailedState() = runTest(main) {
        val viewModel = MatchViewModel(config, scriptedGame(ReferenceMatch.played.summary), noFullMatch, main)

        viewModel.start(home, away, 7L, null, MatchViewMode.INSTANT)
        advanceUntilIdle()

        val failed = viewModel.state.value as MatchScreenState.Failed
        assertThat(failed.failure.error.type).isEqualTo(IllegalArgumentException::class.java.name)
    }

    private fun recordFieldsOf(viewModel: MatchViewModel, scope: CoroutineScope): FieldRecording {
        val fields = CopyOnWriteArrayList<FieldFrame?>()
        val job = scope.launch(UnconfinedTestDispatcher(main.scheduler)) {
            viewModel.state.collect { state ->
                if (state is MatchScreenState.Playing) {
                    fields.add(state.field)
                }
            }
        }
        return FieldRecording(fields, job)
    }

    private class FieldRecording(val fields: List<FieldFrame?>, private val job: Job) {

        fun cancel() = job.cancel()
    }

    private fun scriptedGame(summary: MatchSummary) = HighlightsGame { _, _, _, _, listener, _ ->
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
        val prepare = { homeSquad: Squad, awaySquad: Squad, homeSide: SideSelection, awaySide: SideSelection ->
            val prepared = preparation.prepare(homeSquad, awaySquad, homeSide, awaySide)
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
