package org.tasktelemetry.matchsimulator.android.match

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.CreationExtras
import java.time.Duration
import java.util.concurrent.CancellationException
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import java.util.concurrent.locks.LockSupport
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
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
import org.tasktelemetry.matchsimulator.android.dugout.DugoutRequest
import org.tasktelemetry.matchsimulator.android.selection.MatchSelections
import org.tasktelemetry.matchsimulator.android.selection.MatchViewMode
import org.tasktelemetry.matchsimulator.coach.Coach
import org.tasktelemetry.matchsimulator.coach.MatchMoment
import org.tasktelemetry.matchsimulator.coach.decision.AutomaticCoach
import org.tasktelemetry.matchsimulator.coach.human.DugoutSession
import org.tasktelemetry.matchsimulator.coach.human.HumanCoach
import org.tasktelemetry.matchsimulator.coach.human.TeamSheet
import org.tasktelemetry.matchsimulator.coach.lineup.SideSelection
import org.tasktelemetry.matchsimulator.coach.squad.Squad
import org.tasktelemetry.matchsimulator.dugout.DugoutView
import org.tasktelemetry.matchsimulator.dugout.RosterKind
import org.tasktelemetry.matchsimulator.dugout.RosterRow
import org.tasktelemetry.matchsimulator.dugout.StarRater
import org.tasktelemetry.matchsimulator.dugout.StarScale
import org.tasktelemetry.matchsimulator.engine.MatchEngine
import org.tasktelemetry.matchsimulator.engine.MatchSide
import org.tasktelemetry.matchsimulator.engine.config.EngineConfig
import org.tasktelemetry.matchsimulator.engine.event.MatchEvent
import org.tasktelemetry.matchsimulator.engine.intervention.Intervention
import org.tasktelemetry.matchsimulator.engine.intervention.InterventionResult
import org.tasktelemetry.matchsimulator.engine.team.PlayStyle
import org.tasktelemetry.matchsimulator.live.LiveMatch
import org.tasktelemetry.matchsimulator.live.MatchObserver
import org.tasktelemetry.matchsimulator.live.MatchPreparation
import org.tasktelemetry.matchsimulator.live.PreparedMatch
import org.tasktelemetry.matchsimulator.narration.PitchView
import org.tasktelemetry.matchsimulator.narration.field.ChoreographyConfig
import org.tasktelemetry.matchsimulator.narration.field.FieldChoreographer
import org.tasktelemetry.matchsimulator.narration.field.LiveFullMatch
import org.tasktelemetry.matchsimulator.narration.field.PitchScene
import org.tasktelemetry.matchsimulator.narration.highlights.HighlightBeat
import org.tasktelemetry.matchsimulator.narration.highlights.HighlightsConfigReader
import org.tasktelemetry.matchsimulator.narration.highlights.LiveHighlightsMatch
import org.tasktelemetry.matchsimulator.summary.MatchSummary
import org.tasktelemetry.matchsimulator.summary.MatchSummaryCalculator

@OptIn(ExperimentalCoroutinesApi::class)
class MatchViewModelDugoutTest {

    private val main = StandardTestDispatcher()
    private val config = HighlightsConfigReader().readDefault()
    private val home = ExampleTeams.home()
    private val away = ExampleTeams.away()
    private val engineExecutor: ExecutorService = Executors.newCachedThreadPool { Thread(it, ENGINE_THREAD) }
    private val engineDispatcher = engineExecutor.asCoroutineDispatcher()
    private val summaryOfAnyMatch: MatchSummary = ReferenceMatch.played.summary
    private val noHighlights = HighlightsGame { _, _, _, _, _, _ -> error("the highlights are not played in this test") }
    private val noFullMatch = FullMatchGame { _, _, _, _, _, _ -> error("the full match is not played in this test") }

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
    fun withNoControlledTeamThePlayedMatchIsTheV1OneAndTheRequestIsIgnored() = runTest(main) {
        val viewModel = viewModelPlaying(LiveHighlightsGame.standard(config))
        val recording = recordStatesOf(viewModel, this)

        viewModel.start(home, away, ReferenceMatch.SEED)
        viewModel.state.first { it is MatchScreenState.Playing }
        viewModel.requestDugout()
        val finished = viewModel.state.first { it is MatchScreenState.Finished } as MatchScreenState.Finished
        recording.stop()

        assertThat(finished.lines).isEqualTo(ReferenceMatch.played.toldLines)
        assertThat(finished.result.summary).isEqualTo(ReferenceMatch.played.summary)
        assertThat(finished.result.controlled).isFalse()
        val playing = recording.states().filterIsInstance<MatchScreenState.Playing>()
        assertThat(playing).isNotEmpty()
        assertThat(playing.map { it.dugoutRequest }).containsOnly(DugoutRequest.UNAVAILABLE)
        assertThat(recording.states()).noneMatch { it is MatchScreenState.InDugout }
    }

    @Test
    fun theRowsOfTheDugoutCarryTheLettersOfTheChosenLineup() = runTest(main) {
        val viewModel = viewModelPlaying(LiveHighlightsGame.standard(config))
        val homeLineup = SideSelection.chosen(emptyList(), NaturalLineups.draftFor(home))
        val chosen = MatchSelections(homeLineup, SideSelection.free())

        viewModel.start(home, away, ReferenceMatch.SEED, MatchSide.HOME, selections = chosen)
        viewModel.state.first { it is MatchScreenState.Playing }
        viewModel.requestDugout()
        val opened = viewModel.state.first { it is MatchScreenState.InDugout } as MatchScreenState.InDugout
        viewModel.resume()
        viewModel.state.first { it is MatchScreenState.Finished }

        val onPitch = opened.dugout.view.sections.first { it.kind == RosterKind.ON_PITCH }.rows
        val onBench = opened.dugout.view.sections.first { it.kind == RosterKind.ON_BENCH }.rows
        assertThat(onPitch.map { row -> row.letter }).doesNotContain("")
        assertThat(onBench.map { row -> row.letter }).contains("R")
        assertThat(onPitch.plus(onBench)).allMatch { row -> row.letterEnabled }
    }

    @Test
    fun withASideTheHumanCoachIsOnThatSideAndTheAutomaticOneOnTheOther() = runTest(main) {
        MatchSide.entries.forEach { side ->
            val handed = AtomicReference<PreparedMatch>()
            val viewModel = viewModelPlaying(gameKeeping(handed))

            viewModel.start(home, away, ReferenceMatch.SEED, side)
            val playing = viewModel.state.first { it is MatchScreenState.Playing } as MatchScreenState.Playing
            viewModel.leaveMatch()

            val coaches = handed.get().coaches()
            val human = if (side == MatchSide.HOME) coaches.home() else coaches.away()
            val automatic = if (side == MatchSide.HOME) coaches.away() else coaches.home()
            assertThat(human).isInstanceOf(HumanCoach::class.java)
            assertThat(automatic).isInstanceOf(AutomaticCoach::class.java)
            assertThat(playing.dugoutRequest).isEqualTo(DugoutRequest.AVAILABLE)
        }
    }

    @Test
    fun theDugoutShowsTheStarsOfTheRaterOfTheRequestAndTheWholeScaleWithoutOne() = runTest(main) {
        val windowRater = StarRater(StarScale(HIGH_FLOOR, HIGH_THRESHOLD))
        val starsWithTheWindow = starsInTheDugoutOpenedWith(this, windowRater)
        val starsWithoutRater = starsInTheDugoutOpenedWith(this, null)

        assertThat(starsWithTheWindow).containsOnly(1)
        assertThat(starsWithoutRater).anyMatch { stars -> stars > 1 }
    }

    @Test
    fun severalRequestsOpenOneDugoutAndNoOtherOpensWithoutANewRequest() = runTest(main) {
        val viewModel = viewModelPlaying(LiveHighlightsGame.standard(config))
        val recording = recordStatesOf(viewModel, this)

        viewModel.start(home, away, ReferenceMatch.SEED, MatchSide.HOME)
        viewModel.state.first { it is MatchScreenState.Playing }
        viewModel.requestDugout()
        viewModel.requestDugout()
        viewModel.requestDugout()
        val requested = viewModel.state.value
        viewModel.state.first { it is MatchScreenState.InDugout }
        viewModel.resume()
        viewModel.state.first { it is MatchScreenState.Finished }
        recording.stop()

        assertThat((requested as MatchScreenState.Playing).dugoutRequest).isEqualTo(DugoutRequest.REQUESTED)
        assertThat(openingsIn(recording.states())).isEqualTo(1)
    }

    @Test
    fun theDugoutAppearsAfterTheQueuedBeatsWithTheEngineMinuteAndWithoutThePendingResumePause() = runTest(main) {
        val sheet = ScriptedDugout.sheetAtTheEngineMinute()
        val acceptedInTheDugout = AtomicReference<List<Intervention>>()
        val viewModel = viewModelPlaying(gameOpeningTheDugoutAfterTwoFrames(sheet, acceptedInTheDugout))
        val recording = recordStatesOf(viewModel, this)

        viewModel.start(home, away, 7L, MatchSide.HOME)
        val inDugout = viewModel.state.first { it is MatchScreenState.InDugout } as MatchScreenState.InDugout
        val timeAtTheDugout = testScheduler.currentTime
        viewModel.resume()
        viewModel.state.first { it is MatchScreenState.Finished }
        recording.stop()

        val framePause = config.framePause().toMillis()
        assertThat(timeAtTheDugout).isEqualTo(framePause)
        val beforeTheDugout = recording.states().takeWhile { it !is MatchScreenState.InDugout }
        assertThat(beforeTheDugout.filterIsInstance<MatchScreenState.Playing>().map { it.pitch })
            .containsExactly(ScriptedSegments.viewAt(1), ScriptedSegments.viewAt(2))
        val shownMinute = inDugout.pitch.time().display()
        val engineMinute = sheet.time().display()
        assertThat(engineMinute).isNotEqualTo(shownMinute)
        assertThat(inDugout.dugout.view.header[0]).contains(engineMinute)
        val frameAfterTheDugout = recording.timeOfFirstShowOf(ScriptedSegments.viewAt(3))
        assertThat(frameAfterTheDugout).isEqualTo(timeAtTheDugout)
        assertThat(acceptedInTheDugout.get()).isEmpty()
    }

    @Test
    fun theOutcomesOfTheMovesFollowTheResumeBeforeTheChronicleOfTheMovesAndTheResultTellsTheSeedIsNotEnough() =
        runTest(main) {
            val sheet = ScriptedDugout.sheetAtTheEngineMinute()
            val acceptedInTheDugout = AtomicReference<List<Intervention>>()
            val viewModel = viewModelPlaying(gameOpeningTheDugoutAfterTwoFrames(sheet, acceptedInTheDugout))

            viewModel.start(home, away, 7L, MatchSide.HOME)
            viewModel.state.first { it is MatchScreenState.InDugout }
            viewModel.changeStyle(PlayStyle.ATTACKING)
            val afterStyle = viewModel.state.first {
                it is MatchScreenState.InDugout && it.dugout.lastReply != null
            } as MatchScreenState.InDugout
            val readAgain = viewModel.state.value
            viewModel.resume()
            val finished = viewModel.state.first { it is MatchScreenState.Finished } as MatchScreenState.Finished

            assertThat(afterStyle.dugout.lastReply!!.accepted).isTrue()
            assertThat(readAgain).isEqualTo(afterStyle)
            assertThat(acceptedInTheDugout.get()).hasSize(1)
            assertThat(finished.lines).hasSize(2)
            assertThat(finished.lines[0]).startsWith("Eseguito: ")
            assertThat(finished.lines[1]).isEqualTo(ScriptedSegments.GOAL_TEXT)
            assertThat(finished.result.controlled).isTrue()
        }

    @Test
    fun theSubstitutionProgrammedInTheDugoutIsExecutedAfterTheResume() = runTest(main) {
        val viewModel = viewModelPlaying(LiveHighlightsGame.standard(config))
        val recording = recordStatesOf(viewModel, this)
        val testThread = Thread.currentThread()

        viewModel.start(home, away, ReferenceMatch.SEED, MatchSide.HOME)
        viewModel.state.first { it is MatchScreenState.Playing }
        viewModel.requestDugout()
        val opened = viewModel.state.first { it is MatchScreenState.InDugout } as MatchScreenState.InDugout
        val (leaving, entering) = aSubstitutionIn(opened.dugout.view)
        viewModel.substitute(leaving.number, entering.number)
        val afterMove = viewModel.state.first {
            it is MatchScreenState.InDugout && it.dugout.lastReply != null
        } as MatchScreenState.InDugout
        viewModel.resume()
        val finished = viewModel.state.first { it is MatchScreenState.Finished } as MatchScreenState.Finished
        recording.stop()

        val move = "cambio, fuori ${leaving.name} e dentro ${entering.name}"
        assertThat(afterMove.dugout.lastReply!!.accepted).isTrue()
        assertThat(afterMove.dugout.lastReply.text).startsWith("Accettato: $move")
        assertThat(afterMove.dugout.view.plannedMoves.joinToString("\n")).contains(move)
        assertThat(finished.lines).contains("Eseguito: $move")
        assertThat(finished.result.controlled).isTrue()
        assertThat(recording.threads).containsOnly(testThread)
    }

    @Test
    fun aConfirmedFormationChangeShowsTheNewPositionsAndTheOutOfPositionMarksWithoutReopeningTheDugout() =
        runTest(main) {
            val viewModel = viewModelPlaying(LiveHighlightsGame.standard(config))
            viewModel.start(home, away, ReferenceMatch.SEED, MatchSide.HOME)
            viewModel.state.first { it is MatchScreenState.Playing }
            viewModel.requestDugout()
            val opened = viewModel.state.first { it is MatchScreenState.InDugout } as MatchScreenState.InDugout
            val target = opened.dugout.view.formationChoices.first().formation

            viewModel.proposeFormation(target)
            viewModel.state.first { it is MatchScreenState.InDugout && it.dugout.proposal != null }
            viewModel.confirmProposal()
            val confirmed = viewModel.state.first {
                it is MatchScreenState.InDugout && it.dugout.lastReply != null
            } as MatchScreenState.InDugout
            viewModel.resume()
            viewModel.state.first { it is MatchScreenState.Finished }

            assertThat(positionsOnPitch(confirmed.dugout.view)).isNotEqualTo(positionsOnPitch(opened.dugout.view))
            assertThat(onPitchRows(opened.dugout.view)).noneMatch { row -> row.outOfPosition }
            assertThat(onPitchRows(confirmed.dugout.view)).anyMatch { row -> row.outOfPosition }
        }

    @Test
    fun aPauseWithoutMovesEvenAfterARefusalLeavesTheSameEventsAsTheSameMatchWithoutPause() = runTest(main) {
        val withoutPause = playTheMatchRecordingEvents(pause = false)
        val withPause = playTheMatchRecordingEvents(pause = true)

        assertThat(withoutPause.events).isNotEmpty()
        assertThat(withPause.events).isEqualTo(withoutPause.events)
        assertThat(withPause.summary).isEqualTo(withoutPause.summary)
    }

    @Test
    fun whenTheEngineHasFinishedTheRequestIsMatchOverAtOnceWhileTheAnimationStillHasBeatsToShow() {
        listOf(false, true).forEach { requestedBefore ->
            val engineFinished = CountDownLatch(1)
            val beatsQueued = CountDownLatch(1)
            val viewModel = viewModelPlaying(gameEndingAfterTheScriptedFrames(beatsQueued, engineFinished))
            val recording = recordStatesOutsideATest(viewModel)

            viewModel.start(home, away, 7L, MatchSide.HOME)
            assertThat(beatsQueued.await(SAFETY_TIMEOUT_SECONDS, TimeUnit.SECONDS)).isTrue()
            main.scheduler.runCurrent()
            if (requestedBefore) {
                viewModel.requestDugout()
            }
            val beforeTheEnd = viewModel.state.value as MatchScreenState.Playing
            engineFinished.countDown()
            runMainUntil { isMatchOver(viewModel) }
            val afterTheEnd = viewModel.state.value as MatchScreenState.Playing
            viewModel.requestDugout()
            val afterANewRequest = viewModel.state.value
            main.scheduler.advanceUntilIdle()
            recording.stop()

            assertThat(beforeTheEnd.pitch).isEqualTo(ScriptedSegments.viewAt(1))
            assertThat(beforeTheEnd.dugoutRequest)
                .isEqualTo(if (requestedBefore) DugoutRequest.REQUESTED else DugoutRequest.AVAILABLE)
            assertThat(afterTheEnd.pitch).isEqualTo(ScriptedSegments.viewAt(1))
            assertThat(afterANewRequest).isEqualTo(afterTheEnd)
            val shown = recording.states().filterIsInstance<MatchScreenState.Playing>()
            assertThat(shown.map { it.pitch }.distinct())
                .containsExactly(*(1..SCRIPTED_FRAMES).map { ScriptedSegments.viewAt(it) }.toTypedArray())
            val afterMatchOver = shown.dropWhile { it.dugoutRequest != DugoutRequest.MATCH_OVER }
            assertThat(afterMatchOver.map { it.dugoutRequest }).containsOnly(DugoutRequest.MATCH_OVER)
            assertThat(recording.states()).noneMatch { it is MatchScreenState.InDugout }
            assertThat(viewModel.state.value).isInstanceOf(MatchScreenState.Finished::class.java)
        }
    }

    @Test
    fun theClosingOfTheDugoutAfterTheEndOfTheEngineDoesNotEnableTheButtonAgain() {
        val acceptedInTheDugout = AtomicReference<List<Intervention>>()
        val engineFinished = CountDownLatch(1)
        val sheet = ScriptedDugout.sheetAtTheEngineMinute()
        val viewModel = viewModelPlaying(gameEndingRightAfterTheResume(sheet, acceptedInTheDugout, engineFinished))
        val recording = recordStatesOutsideATest(viewModel)

        viewModel.start(home, away, 7L, MatchSide.HOME)
        runMainUntil { viewModel.state.value is MatchScreenState.InDugout }
        viewModel.resume()
        assertThat(engineFinished.await(SAFETY_TIMEOUT_SECONDS, TimeUnit.SECONDS)).isTrue()
        awaitTheEngineThreadToHaveReturned()
        runMainUntil { isMatchOver(viewModel) }
        main.scheduler.advanceUntilIdle()
        recording.stop()

        val afterTheDugout = recording.states().dropWhile { it !is MatchScreenState.InDugout }
            .filterIsInstance<MatchScreenState.Playing>()
        assertThat(afterTheDugout).isNotEmpty()
        assertThat(afterTheDugout.first().dugoutRequest).isEqualTo(DugoutRequest.MATCH_OVER)
        val afterMatchOver = afterTheDugout.dropWhile { it.dugoutRequest != DugoutRequest.MATCH_OVER }
        assertThat(afterMatchOver).isNotEmpty()
        assertThat(afterMatchOver.map { it.dugoutRequest }).containsOnly(DugoutRequest.MATCH_OVER)
    }

    @Test
    fun aSecondResumeOrACommandSentAfterTheFirstResumeDoesNotReachTheNextDugout() = runTest(main) {
        val sheet = ScriptedDugout.sheetAtTheEngineMinute()
        val acceptedInTheDugouts = CopyOnWriteArrayList<List<Intervention>>()
        val viewModel = viewModelPlaying(gameOpeningTheDugoutTwice(sheet, acceptedInTheDugouts))

        viewModel.start(home, away, 7L, MatchSide.HOME)
        val first = viewModel.state.first { it is MatchScreenState.InDugout } as MatchScreenState.InDugout
        viewModel.resume()
        viewModel.resume()
        viewModel.changeStyle(PlayStyle.ATTACKING)
        val second = viewModel.state.first {
            it is MatchScreenState.InDugout && it.pitch != first.pitch
        } as MatchScreenState.InDugout
        viewModel.changeStyle(PlayStyle.DEFENSIVE)
        val afterANewCommand = viewModel.state.first {
            it is MatchScreenState.InDugout && it.pitch == second.pitch && it.dugout.lastReply != null
        } as MatchScreenState.InDugout
        viewModel.resume()
        viewModel.state.first { it is MatchScreenState.Finished }

        assertThat(second.dugout.lastReply).isNull()
        assertThat(second.dugout.view.plannedMoves).hasSize(1)
        assertThat(afterANewCommand.dugout.view.plannedMoves).hasSize(3)
        assertThat(acceptedInTheDugouts).hasSize(2)
        assertThat(acceptedInTheDugouts[0]).isEmpty()
        assertThat(acceptedInTheDugouts[1]).hasSize(1)
    }

    @Test
    fun leavingTheMatchWithTheDugoutOpenStopsTheEngineClosesTheCoachesAndDeliversNoMoves() = runTest(main) {
        val observation = EngineObservation()
        val viewModel = viewModelPlaying(gameObserving(observation))

        val before = openTheDugoutWithAnAcceptedSubstitution(viewModel)
        viewModel.leaveMatch()

        observation.awaitTheEngineStopped()
        advanceUntilIdle()
        assertThat(observation.stoppedBy.get()).isInstanceOf(CancellationException::class.java)
        assertThat(observation.settledMoves.get()).isZero()
        assertThat(viewModel.state.value).isEqualTo(before)
    }

    @Test
    fun clearingTheViewModelWithTheDugoutOpenStopsTheEngineEvenWithoutLeavingTheMatch() = runTest(main) {
        val observation = EngineObservation()
        val viewModel = viewModelPlaying(gameObserving(observation))

        val before = openTheDugoutWithAnAcceptedSubstitution(viewModel)
        clearTheViewModel(viewModel)

        observation.awaitTheEngineStopped()
        advanceUntilIdle()
        assertThat(observation.stoppedBy.get()).isInstanceOf(CancellationException::class.java)
        assertThat(observation.settledMoves.get()).isZero()
        assertThat(viewModel.state.value).isEqualTo(before)
    }

    @Test
    fun inHighlightsModeTheDugoutAppearsAfterTheReplayThatWasBeingShownHasEnded() = runTest(main) {
        val sheet = ScriptedDugout.sheetAtTheEngineMinute()
        val viewModel = viewModelPlaying(gameOpeningTheDugoutAfterAReplay(sheet))
        val recording = recordStatesOf(viewModel, this)

        viewModel.start(home, away, 7L, MatchSide.HOME)
        val inDugout = viewModel.state.first { it is MatchScreenState.InDugout } as MatchScreenState.InDugout
        viewModel.resume()
        viewModel.state.first { it is MatchScreenState.Finished }
        recording.stop()

        val beforeTheDugout = recording.states().takeWhile { it !is MatchScreenState.InDugout }
            .filterIsInstance<MatchScreenState.Playing>()
        assertThat(beforeTheDugout.first().field).isNotNull()
        assertThat(beforeTheDugout.last().field).isNull()
        assertThat(inDugout.lines).containsExactly(ScriptedSegments.CHANCE_TEXT)
    }

    @Test
    fun inFullMatchModeTheDugoutAppearsAfterTheDeliveredEventsAndTheFieldStaysShown() = runTest(main) {
        val sheet = ScriptedDugout.sheetAtTheEngineMinute()
        val viewModel = viewModelPlayingFullMatch(fullMatchGameOpeningTheDugoutAfterTwoDeliveries(sheet))
        val recording = recordStatesOf(viewModel, this)

        viewModel.start(home, away, 7L, MatchSide.HOME, MatchViewMode.FULL_MATCH)
        val inDugout = viewModel.state.first { it is MatchScreenState.InDugout } as MatchScreenState.InDugout
        viewModel.resume()
        viewModel.state.first { it is MatchScreenState.Finished }
        recording.stop()

        val beforeTheDugout = recording.states().takeWhile { it !is MatchScreenState.InDugout }
            .filterIsInstance<MatchScreenState.Playing>()
        assertThat(beforeTheDugout.map { it.pitch }.distinct())
            .containsExactly(ScriptedSegments.viewAt(1), ScriptedSegments.viewAt(2))
        assertThat(beforeTheDugout.map { it.field }).doesNotContainNull()
        assertThat(inDugout.pitch).isEqualTo(ScriptedSegments.viewAt(2))
        val afterTheDugout = recording.states().dropWhile { it !is MatchScreenState.InDugout }
            .filterIsInstance<MatchScreenState.Playing>()
        assertThat(afterTheDugout.map { it.pitch }).contains(ScriptedSegments.viewAt(3))
    }

    @Test
    fun inFullMatchModeLeavingTheMatchWithTheDugoutOpenStopsTheEngineClosesTheCoachesAndDeliversNoMoves() =
        runTest(main) {
            val observation = EngineObservation()
            val viewModel = viewModelPlayingFullMatch(fullMatchGameObserving(observation))

            val before = openTheDugoutWithAnAcceptedSubstitution(viewModel, MatchViewMode.FULL_MATCH)
            viewModel.leaveMatch()

            assertTheEngineStoppedWithoutMoves(observation, viewModel, before)
        }

    @Test
    fun inFullMatchModeClearingTheViewModelWithTheDugoutOpenStopsTheEngine() = runTest(main) {
        val observation = EngineObservation()
        val viewModel = viewModelPlayingFullMatch(fullMatchGameObserving(observation))

        val before = openTheDugoutWithAnAcceptedSubstitution(viewModel, MatchViewMode.FULL_MATCH)
        clearTheViewModel(viewModel)

        assertTheEngineStoppedWithoutMoves(observation, viewModel, before)
    }

    @Test
    fun aReplayAfterTheClosingOfTheDugoutShowsTheScenesOfTheWholeMatchAtTheirGlobalIndex() = runTest(main) {
        val wholeMatch = WholeMatch()
        val viewModel = viewModelPlaying(gameKeepingTheScenesOfTheWholeMatch(wholeMatch))
        val recording = recordStatesOf(viewModel, this)

        viewModel.start(home, away, ReferenceMatch.SEED, MatchSide.HOME)
        viewModel.state.first { it is MatchScreenState.Playing }
        viewModel.requestDugout()
        viewModel.state.first { it is MatchScreenState.InDugout }
        viewModel.resume()
        viewModel.state.first { it is MatchScreenState.Finished }
        recording.stop()

        val afterTheDugout = recording.states().dropWhile { it !is MatchScreenState.InDugout }
            .filterIsInstance<MatchScreenState.Playing>()
        val replay = framesOfTheFirstReplayIn(afterTheDugout)
        val scenes = wholeMatch.scenes.get()
        val deliveredAtThePause = wholeMatch.deliveredAtTheFirstPause.get()
        assertThat(replay).hasSizeGreaterThanOrEqualTo(2)
        assertThat(deliveredAtThePause).isGreaterThan(0)
        val replayScenes = replay.map { it.scene }
        val firstGlobalIndex = (deliveredAtThePause until scenes.size - replayScenes.size)
            .firstOrNull { start -> replayScenes.indices.all { scenes[start + it] == replayScenes[it] } }
        assertThat(firstGlobalIndex).isNotNull()
        assertThat(replayScenes.first()).isNotIn(scenes.subList(0, deliveredAtThePause))
    }

    private class WholeMatch {

        val scenes = AtomicReference<List<PitchScene>>()
        val deliveredAtTheFirstPause = AtomicInteger(-1)
    }

    private fun assertTheEngineStoppedWithoutMoves(
        observation: EngineObservation,
        viewModel: MatchViewModel,
        before: MatchScreenState,
    ) {
        observation.awaitTheEngineStopped()
        main.scheduler.advanceUntilIdle()
        assertThat(observation.stoppedBy.get()).isInstanceOf(CancellationException::class.java)
        assertThat(observation.settledMoves.get()).isZero()
        assertThat(viewModel.state.value).isEqualTo(before)
    }

    private fun framesOfTheFirstReplayIn(playing: List<MatchScreenState.Playing>): List<FieldFrame> {
        val frames = playing.map { it.field }.dropWhile { it == null }.takeWhile { it != null }.filterNotNull()
        return frames.filterIndexed { index, frame -> index == 0 || frame !== frames[index - 1] }
    }

    private suspend fun openTheDugoutWithAnAcceptedSubstitution(
        viewModel: MatchViewModel,
        viewMode: MatchViewMode = MatchViewMode.HIGHLIGHTS,
    ): MatchScreenState {
        viewModel.start(home, away, ReferenceMatch.SEED, MatchSide.HOME, viewMode)
        viewModel.state.first { it is MatchScreenState.Playing }
        viewModel.requestDugout()
        val opened = viewModel.state.first { it is MatchScreenState.InDugout } as MatchScreenState.InDugout
        val (leaving, entering) = aSubstitutionIn(opened.dugout.view)
        viewModel.substitute(leaving.number, entering.number)
        return viewModel.state.first { it is MatchScreenState.InDugout && it.dugout.lastReply != null }
    }

    private suspend fun starsInTheDugoutOpenedWith(scope: CoroutineScope, starRater: StarRater?): List<Int> {
        val sheet = ScriptedDugout.sheetAtTheEngineMinute()
        val viewModel = viewModelPlaying(gameOpeningTheDugoutAfterAReplay(sheet))
        val recording = recordStatesOf(viewModel, scope)
        if (starRater == null) {
            viewModel.start(home, away, 7L, MatchSide.HOME)
        } else {
            viewModel.start(home, away, 7L, MatchSide.HOME, starRater = starRater)
        }
        val opened = viewModel.state.first { it is MatchScreenState.InDugout } as MatchScreenState.InDugout
        viewModel.resume()
        viewModel.state.first { it is MatchScreenState.Finished }
        recording.stop()
        return opened.dugout.view.sections.flatMap { section -> section.rows }.map { row -> row.stars }
    }

    private fun viewModelPlaying(game: HighlightsGame) =
        MatchViewModel(config, game, noFullMatch, noQuickMatch, engineDispatcher)

    private fun viewModelPlayingFullMatch(game: FullMatchGame) =
        MatchViewModel(config, noHighlights, game, noQuickMatch, engineDispatcher)

    private fun aSubstitutionIn(view: DugoutView): Pair<RosterRow, RosterRow> {
        val onPitch = view.sections.first { it.kind == RosterKind.ON_PITCH }.rows
        val onBench = view.sections.first { it.kind == RosterKind.ON_BENCH }.rows
        val leaving = onPitch.first { row -> row.role != GOALKEEPER_ROLE && onBench.any { it.role == row.role } }
        val entering = onBench.first { it.role == leaving.role }
        return leaving to entering
    }

    private fun onPitchRows(view: DugoutView): List<RosterRow> =
        view.sections.first { it.kind == RosterKind.ON_PITCH }.rows

    private fun positionsOnPitch(view: DugoutView): List<String> =
        onPitchRows(view).map { row -> row.position }

    private fun openingsIn(states: List<MatchScreenState>): Int =
        states.zipWithNext().count { (previous, next) ->
            previous !is MatchScreenState.InDugout && next is MatchScreenState.InDugout
        }

    private fun isMatchOver(viewModel: MatchViewModel): Boolean {
        val state = viewModel.state.value
        return state is MatchScreenState.Playing && state.dugoutRequest == DugoutRequest.MATCH_OVER
    }

    private fun runMainUntil(condition: () -> Boolean) {
        val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(SAFETY_TIMEOUT_SECONDS)
        while (!condition()) {
            check(System.nanoTime() < deadline) { "the condition was not reached within the safety timeout" }
            main.scheduler.runCurrent()
            LockSupport.parkNanos(POLLING_NANOS)
        }
    }

    private fun awaitTheEngineThreadToHaveReturned() {
        val pool = engineExecutor as ThreadPoolExecutor
        val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(SAFETY_TIMEOUT_SECONDS)
        while (pool.activeCount > 0) {
            check(System.nanoTime() < deadline) { "the engine thread did not return within the safety timeout" }
            LockSupport.parkNanos(POLLING_NANOS)
        }
    }

    private fun clearTheViewModel(viewModel: MatchViewModel) {
        val store = ViewModelStore()
        val factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T = viewModel as T
        }
        ViewModelProvider.create(store, factory)[MatchViewModel::class.java]
        store.clear()
    }

    private fun recordStatesOf(viewModel: MatchViewModel, scope: CoroutineScope): StateRecording {
        val recorded = CopyOnWriteArrayList<RecordedState>()
        val job = scope.launch(UnconfinedTestDispatcher(main.scheduler)) {
            viewModel.state.collect {
                recorded.add(RecordedState(main.scheduler.currentTime, Thread.currentThread(), it))
            }
        }
        return StateRecording(recorded, job)
    }

    private fun recordStatesOutsideATest(viewModel: MatchViewModel): StateRecording =
        recordStatesOf(viewModel, CoroutineScope(Job()))

    private fun gameKeeping(handed: AtomicReference<PreparedMatch>): HighlightsGame {
        val preparation = MatchPreparation.standard()
        val handControl = { prepared: PreparedMatch, side: MatchSide, session: DugoutSession ->
            val handedOver = preparation.handControlTo(prepared, side, session)
            handed.set(handedOver)
            handedOver
        }
        return LiveHighlightsGame(preparation::prepare, handControl, LiveHighlightsMatch.standard(config))
    }

    private fun gameObserving(observation: EngineObservation): HighlightsGame {
        val preparation = MatchPreparation.standard()
        val handControl = observingHandControl(preparation, observation)
        val live = LiveHighlightsGame(preparation::prepare, handControl, LiveHighlightsMatch.standard(config))
        return HighlightsGame { homeSquad, awaySquad, seed, selections, listener, control ->
            try {
                live.play(homeSquad, awaySquad, seed, selections, listener, control)
            } catch (stopped: CancellationException) {
                observation.engineStoppedBy(stopped)
                throw stopped
            }
        }
    }

    private suspend fun playTheMatchRecordingEvents(pause: Boolean): PlayedWithEvents {
        val events = CopyOnWriteArrayList<MatchEvent>()
        val preparation = MatchPreparation.standard()
        val prepare = { homeSquad: Squad, awaySquad: Squad, homeSide: SideSelection, awaySide: SideSelection ->
            val prepared = preparation.prepare(homeSquad, awaySquad, homeSide, awaySide)
            val recordingAway = EventRecordingCoach(prepared.coaches().away(), events)
            prepared.withCoach(MatchSide.AWAY, recordingAway)
        }
        val game = LiveHighlightsGame(prepare, preparation::handControlTo, LiveHighlightsMatch.standard(config))
        val viewModel = viewModelPlaying(game)
        viewModel.start(home, away, ReferenceMatch.SEED, MatchSide.HOME)
        if (pause) {
            pauseAndResumeAfterARefusedMove(viewModel)
        }
        val finished = viewModel.state.first { it is MatchScreenState.Finished } as MatchScreenState.Finished
        return PlayedWithEvents(events.toList(), finished.result.summary)
    }

    private suspend fun pauseAndResumeAfterARefusedMove(viewModel: MatchViewModel) {
        viewModel.state.first { it is MatchScreenState.Playing }
        viewModel.requestDugout()
        val opened = viewModel.state.first { it is MatchScreenState.InDugout } as MatchScreenState.InDugout
        val rows = opened.dugout.view.sections
        val goalkeeper = rows.first { it.kind == RosterKind.ON_PITCH }.rows.first { it.role == GOALKEEPER_ROLE }
        val midfielder = rows.first { it.kind == RosterKind.ON_BENCH }.rows.first { it.role == MIDFIELDER_ROLE }
        viewModel.substitute(goalkeeper.number, midfielder.number)
        val refused = viewModel.state.first {
            it is MatchScreenState.InDugout && it.dugout.lastReply != null
        } as MatchScreenState.InDugout
        check(!refused.dugout.lastReply!!.accepted) { "the goalkeeper out must be refused by the engine" }
        check(refused.dugout.lastReply.text.contains("in porta non ci sarebbe esattamente un portiere"))
        viewModel.resume()
    }

    private fun observingHandControl(
        preparation: MatchPreparation,
        observation: EngineObservation,
    ): (PreparedMatch, MatchSide, DugoutSession) -> PreparedMatch = { prepared, side, session ->
        val handedOver = preparation.handControlTo(prepared, side, session)
        val human = handedOver.coaches().home()
        handedOver.withCoach(side, ObservedCoach(human, observation))
    }

    private fun fullMatchGameObserving(observation: EngineObservation): FullMatchGame {
        val preparation = MatchPreparation.standard()
        val handControl = observingHandControl(preparation, observation)
        val live = LiveFullMatchGame(preparation::prepare, handControl, LiveFullMatch.standard(config))
        return FullMatchGame { homeSquad, awaySquad, seed, selections, listener, control ->
            try {
                live.play(homeSquad, awaySquad, seed, selections, listener, control)
            } catch (stopped: CancellationException) {
                observation.engineStoppedBy(stopped)
                throw stopped
            }
        }
    }

    private fun gameKeepingTheScenesOfTheWholeMatch(wholeMatch: WholeMatch): HighlightsGame {
        val preparation = MatchPreparation.standard()
        val liveMatch = LiveMatch(MatchEngine(EngineConfig.defaults()))
        val match = LiveHighlightsMatch.standardWithReplays(config, liveMatch)
        val choreographer = FieldChoreographer(ChoreographyConfig.defaults())
        return HighlightsGame { homeSquad, awaySquad, seed, selections, listener, control ->
            val prepared = preparation.prepare(homeSquad, awaySquad)
            val liveHighlights = match.createLiveHighlights(prepared, listener)
            val coachName = prepared.names().coachOf(control!!.side)
            val delivered = AtomicInteger()
            val countingObserver = object : MatchObserver {
                override fun eventsHappened(newEvents: List<MatchEvent>) {
                    delivered.addAndGet(newEvents.size)
                    liveHighlights.eventsHappened(newEvents)
                }

                override fun matchFinished() = liveHighlights.matchFinished()
            }
            val alignAndRememberThePause = {
                wholeMatch.deliveredAtTheFirstPause.compareAndSet(-1, delivered.get())
                liveHighlights.catchUpForPause()
            }
            val session = control.sessionFor(coachName, alignAndRememberThePause)
            val playable = preparation.handControlTo(prepared, control.side, session)
            val events = liveMatch.play(playable, seed, countingObserver)
            wholeMatch.scenes.set(choreographer.scenesOf(prepared.home(), prepared.away(), events))
            MatchSummaryCalculator().summarize(events)
        }
    }

    private fun gameOpeningTheDugoutAfterAReplay(sheet: TeamSheet) = HighlightsGame { _, _, _, _, listener, control ->
        val session = control!!.sessionFor(COACH_NAME) { listener.chroniclePaused() }
        listener.segmentNarrated(ScriptedSegments.replayStop())
        session.prepareForPause()
        session.open(sheet, ScriptedDugout.plannedMovesAcceptingEverything(sheet))
        listener.chronicleFinished()
        summaryOfAnyMatch
    }

    private fun fullMatchGameOpeningTheDugoutAfterTwoDeliveries(sheet: TeamSheet) =
        FullMatchGame { _, _, _, _, listener, control ->
            val session = control!!.sessionFor(COACH_NAME) { listener.matchPaused() }
            val startingScene = ScriptedSegments.sceneWithBallAt(0.5)
            val movedScene = ScriptedSegments.sceneWithBallAt(0.8)
            val movement = Duration.ofMillis(100)
            val firstDelivery = listOf(
                HighlightBeat.FieldShown(startingScene),
                HighlightBeat.Show.field("frame 1", ScriptedSegments.viewAt(1)),
            )
            val secondDelivery = listOf(
                HighlightBeat.FieldMove(movedScene, movement),
                HighlightBeat.Show.field("frame 2", ScriptedSegments.viewAt(2)),
            )
            val thirdDelivery = listOf(HighlightBeat.Show.field("frame 3", ScriptedSegments.viewAt(3)))
            listener.beatsReady(firstDelivery)
            listener.beatsReady(secondDelivery)
            session.prepareForPause()
            session.open(sheet, ScriptedDugout.plannedMovesAcceptingEverything(sheet))
            listener.beatsReady(thirdDelivery)
            listener.matchFinished()
            summaryOfAnyMatch
        }

    private fun gameOpeningTheDugoutAfterTwoFrames(
        sheet: TeamSheet,
        accepted: AtomicReference<List<Intervention>>,
    ) = HighlightsGame { _, _, _, _, listener, control ->
        val session = control!!.sessionFor(COACH_NAME) { listener.chroniclePaused() }
        listener.segmentNarrated(ScriptedSegments.frameAt(1))
        listener.segmentNarrated(ScriptedSegments.frameAt(2))
        session.prepareForPause()
        val moves = ScriptedDugout.plannedMovesAcceptingEverything(sheet)
        val acceptedMoves = session.open(sheet, moves)
        accepted.set(acceptedMoves)
        val results = acceptedMoves.map { InterventionResult.executed() }
        session.showOutcomes(acceptedMoves, results)
        listener.segmentNarrated(ScriptedSegments.frameAt(3))
        listener.segmentNarrated(ScriptedSegments.stopWithAGoal())
        listener.chronicleFinished()
        summaryOfAnyMatch
    }

    private fun gameOpeningTheDugoutTwice(
        sheet: TeamSheet,
        accepted: MutableList<List<Intervention>>,
    ) = HighlightsGame { _, _, _, _, listener, control ->
        val session = control!!.sessionFor(COACH_NAME) { listener.chroniclePaused() }
        listener.segmentNarrated(ScriptedSegments.frameAt(1))
        session.prepareForPause()
        accepted.add(session.open(sheet, ScriptedDugout.plannedMovesAcceptingEverything(sheet)))
        listener.segmentNarrated(ScriptedSegments.frameAt(2))
        session.prepareForPause()
        accepted.add(session.open(sheet, ScriptedDugout.plannedMovesAcceptingEverything(sheet)))
        listener.chronicleFinished()
        summaryOfAnyMatch
    }

    private fun gameEndingRightAfterTheResume(
        sheet: TeamSheet,
        accepted: AtomicReference<List<Intervention>>,
        engineFinished: CountDownLatch,
    ) = HighlightsGame { _, _, _, _, listener, control ->
        val session = control!!.sessionFor(COACH_NAME) { listener.chroniclePaused() }
        listener.segmentNarrated(ScriptedSegments.frameAt(1))
        session.prepareForPause()
        accepted.set(session.open(sheet, ScriptedDugout.plannedMovesAcceptingEverything(sheet)))
        (2..SCRIPTED_FRAMES).forEach { listener.segmentNarrated(ScriptedSegments.frameAt(it)) }
        listener.chronicleFinished()
        engineFinished.countDown()
        summaryOfAnyMatch
    }

    private fun gameEndingAfterTheScriptedFrames(beatsQueued: CountDownLatch, engineFinished: CountDownLatch) =
        HighlightsGame { _, _, _, _, listener, _ ->
            (1..SCRIPTED_FRAMES).forEach { listener.segmentNarrated(ScriptedSegments.frameAt(it)) }
            beatsQueued.countDown()
            engineFinished.await(SAFETY_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            listener.chronicleFinished()
            summaryOfAnyMatch
        }

    private class RecordedState(val time: Long, val thread: Thread, val state: MatchScreenState)

    private class StateRecording(val recorded: CopyOnWriteArrayList<RecordedState>, val job: Job) {

        fun states(): List<MatchScreenState> = recorded.map { it.state }

        fun timeOfFirstShowOf(view: PitchView): Long =
            recorded.first { (it.state as? MatchScreenState.Playing)?.pitch == view }.time

        fun stop() = job.cancel()

        val threads: List<Thread> get() = recorded.map { it.thread }
    }

    private class PlayedWithEvents(val events: List<MatchEvent>, val summary: MatchSummary)

    private class EngineObservation {

        val stoppedBy = AtomicReference<Throwable>()
        val settledMoves = AtomicInteger()
        private val coachesClosed = CountDownLatch(1)
        private val engineStopped = CountDownLatch(1)

        fun engineStoppedBy(cause: Throwable) {
            stoppedBy.set(cause)
            engineStopped.countDown()
        }

        fun coachClosed() = coachesClosed.countDown()

        fun awaitTheEngineStopped() {
            assertThat(engineStopped.await(SAFETY_TIMEOUT_SECONDS, TimeUnit.SECONDS)).isTrue()
            assertThat(coachesClosed.await(SAFETY_TIMEOUT_SECONDS, TimeUnit.SECONDS)).isTrue()
        }
    }

    private class ObservedCoach(private val real: Coach, private val observation: EngineObservation) :
        Coach by real {

        override fun interventionsSettled(requests: List<Intervention>, results: List<InterventionResult>) {
            observation.settledMoves.incrementAndGet()
            real.interventionsSettled(requests, results)
        }

        override fun close() {
            real.close()
            observation.coachClosed()
        }
    }

    private class EventRecordingCoach(private val real: Coach, private val events: MutableList<MatchEvent>) :
        Coach by real {

        override fun decide(newEvents: List<MatchEvent>, moment: MatchMoment): List<Intervention> {
            events.addAll(newEvents)
            return real.decide(newEvents, moment)
        }
    }

    private companion object {
        const val ENGINE_THREAD = "test-engine-thread"
        const val SAFETY_TIMEOUT_SECONDS = 60L
        const val HIGH_FLOOR = 95
        const val HIGH_THRESHOLD = 99
        const val POLLING_NANOS = 200_000L
        const val SCRIPTED_FRAMES = 4
        const val COACH_NAME = "Giorgio Parodi"
        const val GOALKEEPER_ROLE = "portiere"
        const val MIDFIELDER_ROLE = "centrocampista"
    }
}
