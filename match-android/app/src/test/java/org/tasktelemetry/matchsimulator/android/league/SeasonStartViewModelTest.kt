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
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.Preparing
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.SeasonStartSheet
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.SeasonSummary
import org.tasktelemetry.matchsimulator.league.evolution.SeasonEvolution
import org.tasktelemetry.matchsimulator.league.generation.LeagueFactory
import org.tasktelemetry.matchsimulator.league.model.Season
import org.tasktelemetry.matchsimulator.league.presentation.LeaguePresenter
import org.tasktelemetry.matchsimulator.league.simulation.LeagueSimulator
import org.tasktelemetry.matchsimulator.league.simulation.UserMatchPlanner

private const val WAIT_SECONDS = 20L
private const val WORKER_NAME = "season-start-test-worker"
private const val SEED = 12345L

private val sharedLeagueFactory: LeagueFactory by lazy { LeagueFactory.standard() }

private fun finishedSeasonOfTheBundledLeague(): Season {
    val bundledLeague = sharedLeagueFactory.bundled()
    val userTeam = bundledLeague.groups().first().teamNames().first()
    val season = Season.started(bundledLeague.withUserTeam(userTeam))
    LeagueSimulator.standard().simulateSeason(season)
    return season
}

@Timeout(120)
class SeasonStartViewModelTest {

    private val executor = Executors.newSingleThreadExecutor { task -> workerThreadFor(task) }
    private val worker = executor.asCoroutineDispatcher()
    private val statesAtSaving = CopyOnWriteArrayList<LeagueScreenState>()
    private val evolutions = CopyOnWriteArrayList<SeasonEvolution>()
    private lateinit var repository: InMemorySeasonRepository
    private lateinit var model: LeagueViewModel

    @AfterEach
    fun stopTheWorker() {
        executor.shutdownNow()
    }

    @Test
    fun theNewSeasonShowsTheStartOfTheSeasonAfterSavingItAndBeforeTheHome() {
        openSummary()

        model.startNewSeason()
        settle()

        val expected = LeaguePresenter.italian().seasonStart(evolutions.single()).get()
        assertThat(state()).isEqualTo(SeasonStartSheet(expected))
        assertThat(statesAtSaving).containsExactly(Preparing(Preparation.NEW_SEASON))
        assertThat(repository.savedSeason().seasonNumber()).isEqualTo(evolutions.single().season().seasonNumber())
    }

    @Test
    fun theContinueTileLeadsToTheHomeOfTheNewSeason() {
        openSummary()
        model.startNewSeason()
        settle()

        model.continueAfterSeasonStart()
        settle()

        assertThat(state()).isInstanceOf(Home::class.java)
    }

    @Test
    fun goingBackFromTheStartOfTheSeasonLeadsToTheHomeOfTheNewSeason() {
        openSummary()
        model.startNewSeason()
        settle()

        model.back()
        settle()

        assertThat(state()).isInstanceOf(Home::class.java)
    }

    @Test
    fun theContinueCommandIsIgnoredOutsideTheStartOfTheSeason() {
        openSummary()
        val summary = state()

        model.continueAfterSeasonStart()
        settle()

        assertThat(state()).isEqualTo(summary)
    }

    private fun openSummary() {
        val standard = quietPastProgression()
        val recordingEvolution = { finished: Season ->
            val evolved = standard.evolveNextSeason(finished)
            evolutions.add(evolved)
            evolved
        }
        val progression = SeasonProgression(
            standard.closeRound,
            standard.closeCupTurn,
            standard.startNextSeason,
            ::playQuietPast,
            recordingEvolution,
        )
        repository = InMemorySeasonRepository(finishedSeasonOfTheBundledLeague()) {
            statesAtSaving.add(model.state.value)
        }
        val newLeagues = NewLeagueFactory(sharedLeagueFactory) { SEED }
        val presenter = LeaguePresenter.italian()
        val planner = UserMatchPlanner.standard()
        model = LeagueViewModel(repository, newLeagues, progression, presenter, planner, worker)
        model.continueSaved()
        settle()
        model.openSeasonSummary()
        settle()
        assertThat(state()).isInstanceOf(SeasonSummary::class.java)
    }

    private fun workerThreadFor(task: Runnable): Thread {
        val thread = Thread(task, WORKER_NAME)
        thread.isDaemon = true
        return thread
    }

    private fun state(): LeagueScreenState = model.state.value

    private fun settle() {
        executor.submit(Runnable {}).get(WAIT_SECONDS, TimeUnit.SECONDS)
    }
}
