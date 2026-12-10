package org.tasktelemetry.matchsimulator.android.league

import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.asCoroutineDispatcher
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.NextMatch
import org.tasktelemetry.matchsimulator.android.selection.InMemoryViewModePreference
import org.tasktelemetry.matchsimulator.android.selection.MatchViewMode
import org.tasktelemetry.matchsimulator.android.selection.TeamChoice
import org.tasktelemetry.matchsimulator.league.generation.LeagueFactory
import org.tasktelemetry.matchsimulator.league.model.Season
import org.tasktelemetry.matchsimulator.league.presentation.LeaguePresenter
import org.tasktelemetry.matchsimulator.league.simulation.UserMatchPlanner

private const val SETTLE_SECONDS = 10L
private const val WORKER_NAME = "remembered-view-mode-test-worker"
private const val SEED = 12345L

@Timeout(120)
class RememberedViewModeLeagueTest {

    private val executor = Executors.newSingleThreadExecutor { task -> workerThreadFor(task) }
    private val worker = executor.asCoroutineDispatcher()
    private val bundledLeague by lazy { LeagueFactory.standard().bundled() }
    private val preference = InMemoryViewModePreference()

    @AfterEach
    fun stopTheWorker() {
        executor.shutdownNow()
    }

    @Test
    fun withNothingChosenTheNextMatchOpensOnTheHighlights() {
        val model = newModel()

        assertThat(openNextMatch(model).viewMode).isEqualTo(MatchViewMode.HIGHLIGHTS)
    }

    @Test
    fun theNextMatchOpensOnTheSavedViewModeInsteadOfTheDefault() {
        preference.write(MatchViewMode.QUICK)
        val model = newModel()

        assertThat(openNextMatch(model).viewMode).isEqualTo(MatchViewMode.QUICK)
    }

    @Test
    fun aChosenViewModeIsFoundAgainWhenTheNextMatchIsOpenedByANewViewModel() {
        val firstModel = newModel()
        openNextMatch(firstModel)
        firstModel.chooseViewMode(MatchViewMode.FULL_MATCH)
        settle()

        val secondModel = newModel()

        assertThat(openNextMatch(secondModel).viewMode).isEqualTo(MatchViewMode.FULL_MATCH)
    }

    @Test
    fun aChosenViewModeIsFoundAgainByTheSameViewModelAfterGoingBackAndOpeningAgain() {
        val model = newModel()
        openNextMatch(model)
        model.chooseViewMode(MatchViewMode.QUICK)
        model.back()
        model.openNextMatch()
        settle()

        assertThat(model.state.value).isInstanceOf(NextMatch::class.java)
        assertThat((model.state.value as NextMatch).viewMode).isEqualTo(MatchViewMode.QUICK)
    }

    @Test
    fun theLeagueChoiceIsTheStartingPointOfTheFriendly() {
        val model = newModel()
        openNextMatch(model)
        model.chooseViewMode(MatchViewMode.FULL_MATCH)
        settle()

        val friendlyChoice = TeamChoice.initial(emptyList(), preference.read())

        assertThat(friendlyChoice.viewMode).isEqualTo(MatchViewMode.FULL_MATCH)
    }

    private fun seasonWithUser(): Season {
        val userTeam = bundledLeague.groups().first().teamNames().first()
        val league = bundledLeague.withUserTeam(userTeam)
        return Season(league)
    }

    private fun newModel(): LeagueViewModel {
        val repository = InMemorySeasonRepository(seasonWithUser())
        val newLeagues = NewLeagueFactory(LeagueFactory.standard()) { SEED }
        val progression = SeasonProgression.standard()
        val presenter = LeaguePresenter.italian()
        val planner = UserMatchPlanner.standard()
        return LeagueViewModel(repository, newLeagues, progression, presenter, planner, worker, preference)
    }

    private fun openNextMatch(model: LeagueViewModel): NextMatch {
        model.continueSaved()
        model.openNextMatch()
        settle()
        val current = model.state.value
        assertThat(current).isInstanceOf(NextMatch::class.java)
        return current as NextMatch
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
