package org.tasktelemetry.matchsimulator.android.league

import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.asCoroutineDispatcher
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.Finances
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.Home
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.Standings
import org.tasktelemetry.matchsimulator.league.generation.LeagueFactory
import org.tasktelemetry.matchsimulator.league.model.Season
import org.tasktelemetry.matchsimulator.league.presentation.LeaguePresenter
import org.tasktelemetry.matchsimulator.league.simulation.UserMatchPlanner

private const val SETTLE_SECONDS = 20L
private const val WORKER_NAME = "finances-test-worker"
private const val SEED = 12345L

@Timeout(120)
class FinancesViewModelTest {

    private val executor = Executors.newSingleThreadExecutor { task -> workerThreadFor(task) }
    private val worker = executor.asCoroutineDispatcher()
    private val presenter = LeaguePresenter.italian()
    private lateinit var repository: InMemorySeasonRepository
    private lateinit var model: LeagueViewModel

    @AfterEach
    fun stopTheWorker() {
        executor.shutdownNow()
    }

    @Test
    fun fromTheHomeTheCommandOpensTheScreenWithTheViewOfThePresenterAndBackReturnsToTheHome() {
        val home = openHome(seasonWithEconomyInProgress())
        val saved = repository.savedSeason()

        model.openFinances()
        settle()
        val finances = stateAs<Finances>()
        model.back()
        settle()

        assertThat(finances.view).isEqualTo(presenter.finances(saved))
        assertThat(state()).isEqualTo(home)
    }

    @Test
    fun fromAnotherScreenTheCommandIsIgnored() {
        openHome(seasonWithEconomyInProgress())
        model.openStandings()
        settle()
        val standings = stateAs<Standings>()

        model.openFinances()
        settle()

        assertThat(state()).isSameAs(standings)
    }

    @Test
    fun openingTheScreenDoesNotSaveNorChangeTheSeason() {
        openHome(seasonWithEconomyInProgress())
        val fileBefore = repository.savedFileContent()

        model.openFinances()
        settle()
        model.back()
        settle()

        assertThat(repository.saveAttemptCount).isZero()
        assertThat(repository.savedFileContent()).isEqualTo(fileBefore)
    }

    @Test
    fun whenTheSeasonIsOverTheScreenIsAvailable() {
        openHome(finishedSeasonWithEconomy())
        val saved = repository.savedSeason()

        model.openFinances()
        settle()
        val finances = stateAs<Finances>()

        assertThat(finances.view).isEqualTo(presenter.finances(saved))
    }

    @Test
    fun withoutTheEconomyTheCommandIsIgnored() {
        val home = openHome(seasonWithoutEconomy())

        model.openFinances()
        settle()

        assertThat(state()).isEqualTo(home)
    }

    @Test
    fun theCommandsGoThroughTheSingleExecutorInTheOrderTheyArrive() {
        openHome(seasonWithEconomyInProgress())

        model.openFinances()
        model.back()
        model.openFinances()
        model.back()
        settle()

        assertThat(state()).isInstanceOf(Home::class.java)
    }

    private fun openHome(saved: Season): Home {
        repository = InMemorySeasonRepository(saved)
        val newLeagues = NewLeagueFactory(LeagueFactory.standard()) { SEED }
        val planner = UserMatchPlanner.standard()
        val progression = SeasonProgression.standard()
        model = LeagueViewModel(repository, newLeagues, progression, presenter, planner, worker)
        model.continueSaved()
        settle()
        return stateAs()
    }

    private fun state(): LeagueScreenState = model.state.value

    private inline fun <reified T : LeagueScreenState> stateAs(): T {
        val current = model.state.value
        assertThat(current).isInstanceOf(T::class.java)
        return current as T
    }

    private fun settle() {
        executor.submit(Runnable {}).get(SETTLE_SECONDS, TimeUnit.SECONDS)
    }
}

private fun workerThreadFor(task: Runnable): Thread {
    val worker = Thread(task, WORKER_NAME)
    worker.isDaemon = true
    return worker
}
