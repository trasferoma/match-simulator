package org.tasktelemetry.matchsimulator.android.league

import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.asCoroutineDispatcher
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import org.tasktelemetry.matchsimulator.android.NaturalLineups
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.Home
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.Management
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.Playing
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.Standings
import org.tasktelemetry.matchsimulator.engine.state.Score
import org.tasktelemetry.matchsimulator.league.generation.LeagueFactory
import org.tasktelemetry.matchsimulator.league.model.Season
import org.tasktelemetry.matchsimulator.league.presentation.LeaguePresenter
import org.tasktelemetry.matchsimulator.league.presentation.ManagementView
import org.tasktelemetry.matchsimulator.league.simulation.LeagueSimulator
import org.tasktelemetry.matchsimulator.league.simulation.UserMatchPlanner

private const val SETTLE_SECONDS = 20L
private const val WORKER_NAME = "management-test-worker"
private const val SEED = 12345L
private const val JUDGING_FROM_THE_SIXTH_ROUND = "La dirigenza giudica la classifica dalla 6ª giornata"

@Timeout(120)
class ManagementViewModelTest {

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
        val home = openHome(seasonInProgress(), SeasonProgression.standard())
        val saved = repository.savedSeason()

        model.openManagement()
        settle()
        val management = stateAs<Management>()
        model.back()
        settle()

        assertThat(management.view).isEqualTo(presenter.management(saved))
        assertThat(state()).isEqualTo(home)
    }

    @Test
    fun fromAnotherScreenTheCommandIsIgnored() {
        openHome(seasonInProgress(), SeasonProgression.standard())
        model.openStandings()
        settle()
        val standings = stateAs<Standings>()

        model.openManagement()
        settle()

        assertThat(state()).isSameAs(standings)
    }

    @Test
    fun openingTheScreenDoesNotSaveNorChangeTheSeason() {
        openHome(seasonInProgress(), SeasonProgression.standard())
        val fileBefore = repository.savedFileContent()

        model.openManagement()
        settle()
        model.back()
        settle()

        assertThat(repository.saveAttemptCount).isZero()
        assertThat(repository.savedFileContent()).isEqualTo(fileBefore)
    }

    @Test
    fun theCommandsGoThroughTheSingleExecutorInTheOrderTheyArrive() {
        openHome(seasonInProgress(), SeasonProgression.standard())

        model.openManagement()
        model.back()
        model.openManagement()
        model.back()
        settle()

        assertThat(state()).isInstanceOf(Home::class.java)
    }

    @Test
    fun afterAClosedRoundTheScreenShowsTheNewValue() {
        openHome(seasonInProgress(), SeasonProgression.standard())
        val viewBefore = presenter.management(repository.savedSeason())
        model.openNextMatch()
        model.play()
        settle()
        val playing = stateAs<Playing>()
        model.finishMatch(playing.matchKey, summaryOf(Score(1, 0)))
        settle()
        model.leaveResult()
        settle()

        model.openManagement()
        settle()
        val management = stateAs<Management>()

        assertThat(management.view).isEqualTo(presenter.management(repository.savedSeason()))
        assertThat(management.view).isNotEqualTo(viewBefore)
    }

    @Test
    fun whenTheSeasonIsOverTheScreenIsAvailable() {
        openHome(finishedSeason(), SeasonProgression.standard())
        val saved = repository.savedSeason()

        model.openManagement()
        settle()
        val management = stateAs<Management>()

        assertThat(management.view).isEqualTo(presenter.management(saved))
    }

    @Test
    fun fromTheFirstRoundTheScreenShowsTheObjectivesOfTheLeagueAndTheCup() {
        openHome(seasonInProgress(), SeasonProgression.standard())

        val view = openManagementView()

        assertThat(view.objectiveLine()).startsWith("Obiettivo della stagione: arrivare entro il ")
        assertThat(view.objectiveStatusLine()).isEqualTo(JUDGING_FROM_THE_SIXTH_ROUND)
        assertThat(view.cupObjectiveLine()).startsWith("Obiettivo in coppa: ")
        assertThat(view.cupStatusLine()).isEqualTo("Coppa in corso")
    }

    @Test
    fun afterAClosedRoundTheStatusStillSaysWhenTheJudgingStarts() {
        openHome(seasonInProgress(), SeasonProgression.standard())
        playTheFirstRound()

        val view = openManagementView()

        assertThat(view.objectiveStatusLine()).isEqualTo(JUDGING_FROM_THE_SIXTH_ROUND)
    }

    @Test
    fun whenTheSeasonIsOverTheStatusGivesTheVerdictOfTheClassification() {
        openHome(finishedSeason(), SeasonProgression.standard())

        val view = openManagementView()

        assertThat(view.objectiveStatusLine()).startsWith("Stagione chiusa al ")
        assertThat(view.objectiveStatusLine()).containsPattern("obiettivo (raggiunto|mancato)$")
    }

    private fun openManagementView(): ManagementView {
        model.openManagement()
        settle()
        return stateAs<Management>().view
    }

    private fun playTheFirstRound() {
        model.openNextMatch()
        model.play()
        settle()
        val playing = stateAs<Playing>()
        model.finishMatch(playing.matchKey, summaryOf(Score(1, 0)))
        settle()
        model.leaveResult()
        settle()
    }

    private fun userTeam(): String = bundledLeague.groups().first().teamNames().first()

    private fun seasonInProgress(): Season {
        val user = userTeam()
        val season = Season.started(bundledLeague.withUserTeam(user))
        val lineup = NaturalLineups.draftFor(bundledLeague.teamNamed(user).squad())
        season.confirmUserLineup(lineup, emptyList())
        return season
    }

    private fun finishedSeason(): Season {
        val season = Season.started(bundledLeague.withUserTeam(userTeam()))
        LeagueSimulator.standard().simulateSeason(season)
        return season
    }

    private fun openHome(saved: Season, progression: SeasonProgression): Home {
        repository = InMemorySeasonRepository(saved)
        val newLeagues = NewLeagueFactory(LeagueFactory.standard()) { SEED }
        val planner = UserMatchPlanner.standard()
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
