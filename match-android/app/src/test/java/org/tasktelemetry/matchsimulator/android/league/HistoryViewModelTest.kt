package org.tasktelemetry.matchsimulator.android.league

import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.asCoroutineDispatcher
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.History
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.Home
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.PlayerSheet
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.Standings
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.TeamSheet
import org.tasktelemetry.matchsimulator.league.generation.LeagueFactory
import org.tasktelemetry.matchsimulator.league.model.Season
import org.tasktelemetry.matchsimulator.league.presentation.LeaguePresenter
import org.tasktelemetry.matchsimulator.league.presentation.SquadView
import org.tasktelemetry.matchsimulator.league.simulation.LeagueSimulator
import org.tasktelemetry.matchsimulator.league.simulation.UserMatchPlanner

private const val SETTLE_SECONDS = 20L
private const val WORKER_NAME = "history-test-worker"
private const val SEED = 12345L

@Timeout(120)
class HistoryViewModelTest {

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
    fun fromTheHomeTheCommandOpensTheScreenWithTheViewOfThePresenterAndBackReturnsToTheHome() {
        val home = openHome(seasonInProgress())
        val saved = repository.savedSeason()

        model.openHistory()
        settle()
        val history = stateAs<History>()
        model.back()
        settle()

        assertThat(history.view).isEqualTo(presenter.history(saved))
        assertThat(state()).isEqualTo(home)
    }

    @Test
    fun fromAnotherScreenTheCommandIsIgnored() {
        openHome(seasonInProgress())
        model.openStandings()
        settle()
        val standings = stateAs<Standings>()

        model.openHistory()
        settle()

        assertThat(state()).isSameAs(standings)
    }

    @Test
    fun openingTheScreenDoesNotSaveNorChangeTheSeason() {
        openHome(seasonInProgress())
        val fileBefore = repository.savedFileContent()

        model.openHistory()
        settle()
        model.back()
        settle()

        assertThat(repository.saveAttemptCount).isZero()
        assertThat(repository.savedFileContent()).isEqualTo(fileBefore)
    }

    @Test
    fun theCommandsGoThroughTheSingleExecutorInTheOrderTheyArrive() {
        openHome(seasonInProgress())

        model.openHistory()
        model.back()
        model.openHistory()
        model.back()
        settle()

        assertThat(state()).isInstanceOf(Home::class.java)
    }

    @Test
    fun inTheFirstSeasonTheScreenCarriesTheEmptyHistory() {
        openHome(seasonInProgress())

        model.openHistory()
        settle()
        val view = stateAs<History>().view

        assertThat(view.lines()).isEmpty()
        assertThat(view.emptyText()).isNotBlank()
    }

    @Test
    fun afterTheSeasonChangeTheScreenShowsTheSeasonJustArchived() {
        openHome(finishedSeason())
        startTheFollowingSeason()

        model.openHistory()
        settle()
        val view = stateAs<History>().view

        assertThat(view).isEqualTo(presenter.history(repository.savedSeason()))
        assertThat(view.lines()).hasSize(1)
        assertThat(view.lines().single().seasonLine()).startsWith("Stagione 1:")
    }

    @Test
    fun theEntryOfAnArchivedSeasonCarriesTheLinesOfTheTopScorerAndOfTheBestGoalkeeper() {
        openHome(finishedSeason())
        startTheFollowingSeason()

        model.openHistory()
        settle()
        val line = stateAs<History>().view.lines().single()

        assertThat(line.scorersLine()).startsWith("Capocannoniere:")
        assertThat(line.goalkeepersLine()).startsWith("Miglior portiere:")
    }

    @Test
    fun thePlayerOpenedFromTheSquadCarriesThePastRatingsOfTheArchivedSeason() {
        openHome(finishedSeason())
        startTheFollowingSeason()
        val saved = repository.savedSeason()
        model.openSquad()
        settle()
        val squad = stateAs<TeamSheet>().squad
        val index = indexOfAPlayerWithPastRatings(saved, squad)

        model.openPlayer(index)
        settle()
        val player = stateAs<PlayerSheet>().player

        assertThat(player.pastRatings().lines()).isNotEmpty()
        assertThat(player.pastRatings().title()).isNotBlank()
        assertThat(player).isEqualTo(presenter.playerDetailOf(saved, squad.teamName(), index))
    }

    @Test
    fun aPlayerWithoutPastRatingsIsOpenedWithTheEmptyView() {
        openHome(seasonInProgress())
        model.openSquad()
        settle()
        val squad = stateAs<TeamSheet>().squad
        val index = rosterIndexesOf(squad).first()

        model.openPlayer(index)
        settle()
        val player = stateAs<PlayerSheet>().player

        assertThat(player.pastRatings().lines()).isEmpty()
    }

    private fun startTheFollowingSeason() {
        model.openSeasonSummary()
        settle()
        model.startNewSeason()
        settle()
        model.continueAfterSeasonStart()
        settle()
        assertThat(state()).isInstanceOf(Home::class.java)
    }

    private fun indexOfAPlayerWithPastRatings(saved: Season, squad: SquadView): Int =
        rosterIndexesOf(squad).first { index ->
            presenter.playerDetailOf(saved, squad.teamName(), index).pastRatings().lines().isNotEmpty()
        }

    private fun rosterIndexesOf(squad: SquadView): List<Int> =
        squad.groups()
            .flatMap { group -> group.players() }
            .filter { player -> !player.youth() }
            .map { player -> player.index() }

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
