package org.tasktelemetry.matchsimulator.android.league

import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.asCoroutineDispatcher
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.Home
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.LeagueFailed
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.Preparing
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.SeasonStartSheet
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.SeasonSummary
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.Start
import org.tasktelemetry.matchsimulator.league.generation.LeagueFactory
import org.tasktelemetry.matchsimulator.league.evolution.SeasonEvolution
import org.tasktelemetry.matchsimulator.league.model.Season
import org.tasktelemetry.matchsimulator.league.presentation.LeaguePresenter
import org.tasktelemetry.matchsimulator.league.simulation.LeagueSimulator
import org.tasktelemetry.matchsimulator.league.simulation.UserMatchPlanner

private const val WAIT_SECONDS = 20L
private const val WORKER_NAME = "season-transition-test-worker"
private const val SEED = 12345L

private val sharedLeagueFactory: LeagueFactory by lazy { LeagueFactory.standard() }

private val finishedSeasonOfTheBundledLeague: Season by lazy { playedSeasonOfTheBundledLeague() }

private fun playedSeasonOfTheBundledLeague(): Season {
    val bundledLeague = sharedLeagueFactory.bundled()
    val userTeam = bundledLeague.groups().first().teamNames().first()
    val leagueWithUser = bundledLeague.withUserTeam(userTeam)
    val season = Season.started(leagueWithUser)
    LeagueSimulator.standard().simulateSeason(season)
    return season
}

private fun seasonInProgress(): Season {
    val bundledLeague = sharedLeagueFactory.bundled()
    val userTeam = bundledLeague.groups().first().teamNames().first()
    val leagueWithUser = bundledLeague.withUserTeam(userTeam)
    return Season.started(leagueWithUser)
}

private fun workerThreadFor(task: Runnable): Thread {
    val worker = Thread(task, WORKER_NAME)
    worker.isDaemon = true
    return worker
}

private data class StartingCall(val stateAtEntry: LeagueScreenState, val thread: Thread)

private class NextSeasonRecorder(
    private val observeState: () -> LeagueScreenState,
    private val delegate: (Season) -> Season,
) {

    val calls = CopyOnWriteArrayList<StartingCall>()

    @Volatile
    var failure: Throwable? = null

    fun start(finished: Season): Season {
        calls.add(StartingCall(observeState(), Thread.currentThread()))
        failure?.let { programmed -> throw programmed }
        return delegate(finished)
    }
}

@Timeout(120)
class SeasonTransitionViewModelTest {

    private val executor = Executors.newSingleThreadExecutor { task -> workerThreadFor(task) }
    private val worker = executor.asCoroutineDispatcher()
    private val statesAtSaving = CopyOnWriteArrayList<LeagueScreenState>()
    private val standardProgression = quietPastProgression()
    private val starter = NextSeasonRecorder({ model.state.value }, standardProgression.startNextSeason)
    private lateinit var repository: InMemorySeasonRepository
    private lateinit var model: LeagueViewModel

    @AfterEach
    fun stopTheWorker() {
        executor.shutdownNow()
    }

    @Test
    fun theTileOfTheEndOfTheSeasonOpensTheReviewOfThePresenter() {
        val finished = finishedSeasonOfTheBundledLeague
        openHomeOn(finished)

        model.openSeasonSummary()
        settle()

        val expected = LeaguePresenter.italian().seasonReview(finished)
        assertThat(state()).isEqualTo(SeasonSummary(expected))
    }

    @Test
    fun theReviewDoesNotOpenWhileTheSeasonIsInProgress() {
        openHomeOn(seasonInProgress())
        val home = state()

        model.openSeasonSummary()
        settle()

        assertThat(state()).isEqualTo(home)
    }

    @Test
    fun goingBackFromTheReviewReturnsToTheHomeOfTheFinishedSeason() {
        openHomeOn(finishedSeasonOfTheBundledLeague)
        val home = state()
        model.openSeasonSummary()
        settle()

        model.back()
        settle()

        assertThat(state()).isEqualTo(home)
    }

    @Test
    fun theNewSeasonIsSavedBeforeTheHomeAndTheHomeStartsFromTheFirstRound() {
        openSummaryOn(finishedSeasonOfTheBundledLeague)

        model.startNewSeason()
        settle()
        model.continueAfterSeasonStart()
        settle()

        val home = stateAs<Home>()
        val saved = repository.savedSeason()
        assertThat(statesAtSaving).containsExactly(Preparing(Preparation.NEW_SEASON))
        assertThat(home.home.roundHeading()).isEqualTo("Giornata 1")
        assertThat(saved.closedRoundCount()).isZero()
        assertThat(saved.isOver()).isFalse()
        assertThat(saved.pendingCupTurn()).isEmpty()
        assertThat(saved.cup().isComplete()).isFalse()
    }

    @Test
    fun theHomeOfTheNewSeasonShowsTheObjectiveOfItsOwnLeague() {
        openSummaryOn(finishedSeasonOfTheBundledLeague)

        model.startNewSeason()
        settle()
        model.continueAfterSeasonStart()
        settle()

        val home = stateAs<Home>()
        val managementLine = LeaguePresenter.italian().management(repository.savedSeason()).objectiveLine()
        val position = managementLine.substringAfter("entro il ").substringBefore("°")
        assertThat(home.home.objectiveLine()).startsWith("Obiettivo: entro il $position° posto")
    }

    @Test
    fun theNewSeasonKeepsTheClubsAndTheTeamOfTheUser() {
        val finished = finishedSeasonOfTheBundledLeague
        openSummaryOn(finished)

        model.startNewSeason()
        settle()

        val saved = repository.savedSeason()
        assertThat(saved.league().userTeamName()).isEqualTo(finished.league().userTeamName())
        assertThat(teamNamesOf(saved)).containsExactlyInAnyOrderElementsOf(teamNamesOf(finished))
    }

    @Test
    fun theStarterRunsOnTheSingleWorkerWithThePreparationAlreadyPublished() {
        openSummaryOn(finishedSeasonOfTheBundledLeague)

        model.startNewSeason()
        settle()

        val call = starter.calls.single()
        assertThat(call.stateAtEntry).isEqualTo(Preparing(Preparation.NEW_SEASON))
        assertThat(call.thread.name).isEqualTo(WORKER_NAME)
    }

    @Test
    fun theNewSeasonRequestedTwiceIsStartedOnce() {
        openSummaryOn(finishedSeasonOfTheBundledLeague)

        model.startNewSeason()
        model.startNewSeason()
        settle()

        assertThat(starter.calls).hasSize(1)
        assertThat(repository.savedCount).isEqualTo(1)
    }

    @Test
    fun theNewSeasonIsNotStartedOutsideTheReview() {
        openHomeOn(finishedSeasonOfTheBundledLeague)
        val home = state()

        model.startNewSeason()
        settle()

        assertThat(state()).isEqualTo(home)
        assertThat(starter.calls).isEmpty()
    }

    @Test
    fun aFailureOfTheStarterShowsTheErrorAndBackReturnsToTheStartScreen() {
        openHomeOn(finishedSeasonOfTheBundledLeague)
        starter.failure = IllegalStateException("the series has more than one group")

        model.openSeasonSummary()
        settle()

        assertThat(state()).isEqualTo(LeagueFailed("the series has more than one group"))
        assertThat(repository.savedCount).isZero()

        model.back()
        settle()

        assertThat(state()).isEqualTo(Start(saveAvailable = true, pendingOverwrite = null))
    }

    @Test
    fun theReviewShowsTheEvolutionOfTheRosterOfThePreviewedSeason() {
        openHomeOnWithTheRealEvolution(finishedSeasonOfTheBundledLeague)

        model.openSeasonSummary()
        settle()

        val evolution = stateAs<SeasonSummary>().evolution
        assertThat(evolution).isNotNull()
        assertThat(evolution!!.title()).isEqualTo("Evoluzione della rosa")
    }

    @Test
    fun theNewSeasonAdoptsTheSeasonOfThePreviewWithoutComputingItAgain() {
        val previews = CopyOnWriteArrayList<Season>()
        val counting = { finished: Season ->
            val evolved = standardProgression.evolveNextSeason(finished)
            previews.add(evolved.season())
            evolved
        }
        openHomeOnWith(finishedSeasonOfTheBundledLeague, counting)
        model.openSeasonSummary()
        settle()

        model.startNewSeason()
        settle()

        assertThat(previews).hasSize(1)
        assertThat(repository.savedSeason().league().seed()).isEqualTo(previews.single().league().seed())
        assertThat(state()).isInstanceOf(SeasonStartSheet::class.java)
    }

    @Test
    fun theReviewPublishesThePreparationWhileThePreviewIsComputed() {
        openHomeOn(finishedSeasonOfTheBundledLeague)

        model.openSeasonSummary()
        settle()

        assertThat(starter.calls.single().stateAtEntry).isEqualTo(Preparing(Preparation.NEW_SEASON))
    }

    private fun openSummaryOn(finished: Season) {
        openHomeOn(finished)
        model.openSeasonSummary()
        settle()
        assertThat(state()).isInstanceOf(SeasonSummary::class.java)
    }

    private fun openHomeOn(season: Season) {
        val progression = SeasonProgression(
            standardProgression.closeRound,
            standardProgression.closeCupTurn,
            starter::start,
            ::playQuietPast,
        )
        openHomeWith(season, progression)
    }

    private fun openHomeOnWithTheRealEvolution(season: Season) =
        openHomeOnWith(season, standardProgression.evolveNextSeason)

    private fun openHomeOnWith(season: Season, evolve: (Season) -> SeasonEvolution) {
        val progression = SeasonProgression(
            standardProgression.closeRound,
            standardProgression.closeCupTurn,
            standardProgression.startNextSeason,
            ::playQuietPast,
            evolve,
        )
        openHomeWith(season, progression)
    }

    private fun openHomeWith(season: Season, progression: SeasonProgression) {
        repository = InMemorySeasonRepository(season) { statesAtSaving.add(model.state.value) }
        val newLeagues = NewLeagueFactory(sharedLeagueFactory) { SEED }
        val presenter = LeaguePresenter.italian()
        val planner = UserMatchPlanner.standard()
        model = LeagueViewModel(repository, newLeagues, progression, presenter, planner, worker)
        model.continueSaved()
        settle()
        assertThat(state()).isInstanceOf(Home::class.java)
    }

    private fun teamNamesOf(season: Season): List<String> =
        season.league().groups().flatMap { group -> group.teamNames() }

    private fun state(): LeagueScreenState = model.state.value

    private inline fun <reified T : LeagueScreenState> stateAs(): T {
        val current = model.state.value
        assertThat(current).isInstanceOf(T::class.java)
        return current as T
    }

    private fun settle() {
        executor.submit(Runnable {}).get(WAIT_SECONDS, TimeUnit.SECONDS)
    }
}
