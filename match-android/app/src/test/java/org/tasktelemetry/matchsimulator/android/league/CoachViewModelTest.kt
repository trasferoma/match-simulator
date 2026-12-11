package org.tasktelemetry.matchsimulator.android.league

import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.asCoroutineDispatcher
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import org.tasktelemetry.matchsimulator.android.NaturalLineups
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.Coach
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.Home
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.Standings
import org.tasktelemetry.matchsimulator.league.generation.LeagueFactory
import org.tasktelemetry.matchsimulator.league.model.Season
import org.tasktelemetry.matchsimulator.league.presentation.LeaguePresenter
import org.tasktelemetry.matchsimulator.league.simulation.UserMatchPlanner

private const val SETTLE_SECONDS = 20L
private const val WORKER_NAME = "coach-test-worker"
private const val SEED = 12345L

@Timeout(120)
class CoachViewModelTest {

    private val executor = Executors.newSingleThreadExecutor { task -> coachWorkerThreadFor(task) }
    private val worker = executor.asCoroutineDispatcher()
    private val bundledLeague by lazy { LeagueFactory.standard().bundled() }
    private val presenter = LeaguePresenter.italian()
    private lateinit var repository: InMemorySeasonRepository
    private lateinit var model: LeagueViewModel

    @AfterEach
    fun stopTheWorker() {
        executor.shutdownNow()
    }

    @Test
    fun fromTheHomeTheCommandOpensTheScreenWithTheViewOfThePresenterAndBackReturnsToTheHome() {
        val home = openHome(seasonInProgress())
        val saved = repository.savedSeason()

        model.openCoach()
        settle()
        val coach = stateAs<Coach>()
        model.back()
        settle()

        assertThat(coach.view).isEqualTo(presenter.coach(saved))
        assertThat(state()).isEqualTo(home)
    }

    @Test
    fun fromAnotherScreenTheCommandIsIgnored() {
        openHome(seasonInProgress())
        model.openStandings()
        settle()
        val standings = stateAs<Standings>()

        model.openCoach()
        settle()

        assertThat(state()).isSameAs(standings)
    }

    @Test
    fun openingTheScreenDoesNotSaveNorChangeTheSeason() {
        openHome(seasonInProgress())
        val fileBefore = repository.savedFileContent()

        model.openCoach()
        settle()
        model.back()
        settle()

        assertThat(repository.saveAttemptCount).isZero()
        assertThat(repository.savedFileContent()).isEqualTo(fileBefore)
    }

    @Test
    fun theViewHasOneGradePerDepartmentWithinTheScale() {
        openHome(seasonInProgress())

        model.openCoach()
        settle()
        val departments = stateAs<Coach>().view.departments()

        assertThat(departments).hasSize(4)
        for (department in departments) {
            assertThat(department.grade()).isBetween(1, department.maxGrade())
        }
    }

    private fun userTeam(): String = bundledLeague.groups().first().teamNames().first()

    private fun seasonInProgress(): Season {
        val user = userTeam()
        val season = Season.started(bundledLeague.withUserTeam(user))
        val lineup = NaturalLineups.draftFor(bundledLeague.teamNamed(user).squad())
        season.confirmUserLineup(lineup, emptyList())
        return season
    }

    private fun openHome(saved: Season): Home {
        repository = InMemorySeasonRepository(saved)
        val newLeagues = NewLeagueFactory(LeagueFactory.standard()) { SEED }
        val planner = UserMatchPlanner.standard()
        model = LeagueViewModel(repository, newLeagues, SeasonProgression.standard(), presenter, planner, worker)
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

private fun coachWorkerThreadFor(task: Runnable): Thread {
    val worker = Thread(task, WORKER_NAME)
    worker.isDaemon = true
    return worker
}
