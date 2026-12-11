package org.tasktelemetry.matchsimulator.android.league

import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.asCoroutineDispatcher
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.Home
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.Leaders
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.SeasonSummary
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.Standings
import org.tasktelemetry.matchsimulator.league.generation.LeagueFactory
import org.tasktelemetry.matchsimulator.league.model.Season
import org.tasktelemetry.matchsimulator.league.presentation.LeaguePresenter
import org.tasktelemetry.matchsimulator.league.simulation.LeagueSimulator
import org.tasktelemetry.matchsimulator.league.simulation.UserMatchPlanner

private const val SETTLE_SECONDS = 20L
private const val WORKER_NAME = "leaders-test-worker"
private const val SEED = 12345L

@Timeout(120)
class LeadersViewModelTest {

    private val executor = Executors.newSingleThreadExecutor { task -> workerThreadFor(task) }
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
    fun fromTheHomeTheScorersCommandOpensTheScorersOfTheUserGroupAndBackReturnsToTheHome() {
        val home = openHome(seasonInProgress())
        val saved = repository.savedSeason()

        model.openScorers()
        settle()
        val leaders = stateAs<Leaders>()
        model.back()
        settle()

        assertThat(leaders.board).isEqualTo(presenter.leaders(saved))
        assertThat(leaders.selectedKind).isEqualTo(LeadersKind.SCORERS)
        assertThat(leaders.selectedGroup).isEqualTo(leaders.board.userGroupIndex())
        assertThat(state()).isEqualTo(home)
    }

    @Test
    fun fromTheHomeTheGoalkeepersCommandOpensTheGoalkeepersOfTheUserGroup() {
        openHome(seasonInProgress())

        model.openGoalkeepers()
        settle()
        val leaders = stateAs<Leaders>()

        assertThat(leaders.selectedKind).isEqualTo(LeadersKind.GOALKEEPERS)
        assertThat(leaders.selectedGroup).isEqualTo(leaders.board.userGroupIndex())
    }

    @Test
    fun anotherGroupAndTheOtherRankingCanBeChosenAndAnUnknownGroupIsIgnored() {
        openHome(seasonInProgress())
        model.openScorers()
        settle()
        val opened = stateAs<Leaders>()
        val otherGroup = otherGroupThan(opened)

        model.selectLeadersGroup(otherGroup)
        model.selectLeadersKind(LeadersKind.GOALKEEPERS)
        settle()
        val chosen = stateAs<Leaders>()
        model.selectLeadersGroup(opened.board.groups().size)
        settle()

        assertThat(chosen.selectedGroup).isEqualTo(otherGroup)
        assertThat(chosen.selectedKind).isEqualTo(LeadersKind.GOALKEEPERS)
        assertThat(chosen.board).isEqualTo(opened.board)
        assertThat(state()).isEqualTo(chosen)
    }

    @Test
    fun fromAnotherScreenTheCommandsAreIgnored() {
        openHome(seasonInProgress())
        model.openStandings()
        settle()
        val standings = stateAs<Standings>()

        model.openScorers()
        model.openGoalkeepers()
        model.selectLeadersKind(LeadersKind.GOALKEEPERS)
        settle()

        assertThat(state()).isSameAs(standings)
    }

    @Test
    fun openingTheScreenDoesNotSaveNorChangeTheSeason() {
        openHome(seasonInProgress())
        val fileBefore = repository.savedFileContent()

        model.openScorers()
        model.selectLeadersKind(LeadersKind.GOALKEEPERS)
        model.back()
        settle()

        assertThat(repository.saveAttemptCount).isZero()
        assertThat(repository.savedFileContent()).isEqualTo(fileBefore)
    }

    @Test
    fun theCommandsGoThroughTheSingleExecutorInTheOrderTheyArrive() {
        openHome(seasonInProgress())

        model.openScorers()
        model.selectLeadersKind(LeadersKind.GOALKEEPERS)
        model.back()
        model.openGoalkeepers()
        settle()
        val leaders = stateAs<Leaders>()

        assertThat(leaders.selectedKind).isEqualTo(LeadersKind.GOALKEEPERS)
    }

    @Test
    fun withTheSeasonFinishedTheScreenIsReachableBeforeTheSeasonEndSummary() {
        openHome(finishedSeason())
        val saved = repository.savedSeason()

        model.openScorers()
        settle()
        val leaders = stateAs<Leaders>()
        model.back()
        settle()
        model.openSeasonSummary()
        settle()

        assertThat(leaders.board).isEqualTo(presenter.leaders(saved))
        assertThat(leaders.board.groups().first().scorerLines()).isNotEmpty()
        assertThat(state()).isInstanceOf(SeasonSummary::class.java)
    }

    private fun otherGroupThan(leaders: Leaders): Int {
        val groupCount = leaders.board.groups().size
        assertThat(groupCount).isGreaterThan(1)
        return (leaders.selectedGroup + 1) % groupCount
    }

    private fun userTeam(): String = bundledLeague.groups().first().teamNames().first()

    private fun seasonInProgress(): Season = Season.started(bundledLeague.withUserTeam(userTeam()))

    private fun finishedSeason(): Season {
        val season = seasonInProgress()
        LeagueSimulator.standard().simulateSeason(season)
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

private fun workerThreadFor(task: Runnable): Thread {
    val worker = Thread(task, WORKER_NAME)
    worker.isDaemon = true
    return worker
}
