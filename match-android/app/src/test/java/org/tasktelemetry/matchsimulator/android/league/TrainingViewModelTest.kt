package org.tasktelemetry.matchsimulator.android.league

import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.asCoroutineDispatcher
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource
import org.tasktelemetry.matchsimulator.android.NaturalLineups
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.Coach
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.Home
import org.tasktelemetry.matchsimulator.league.generation.LeagueFactory
import org.tasktelemetry.matchsimulator.league.management.morale.TrainingChoice
import org.tasktelemetry.matchsimulator.league.model.Season
import org.tasktelemetry.matchsimulator.league.presentation.LeaguePresenter
import org.tasktelemetry.matchsimulator.league.simulation.UserMatchPlanner

private const val SETTLE_SECONDS = 20L
private const val WORKER_NAME = "training-test-worker"
private const val SEED = 12345L
private const val REST_MORALE_TENTHS = 20

enum class IgnoredCommand {
    REQUEST_OF_A_BLOCKED_BUTTON,
    CONFIRMATION_WITHOUT_REQUEST,
    COMMANDS_FROM_ANOTHER_SCREEN,
}

@Timeout(120)
class TrainingViewModelTest {

    private val executor = Executors.newSingleThreadExecutor { task -> trainingWorkerThreadFor(task) }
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
    fun theChoiceChangesNothingUntilConfirmedAndOnceConfirmedIsAppliedSavedAndShownAsPending() {
        openHome(seasonInProgress())
        val moraleBefore = savedUserMoraleTenths()
        model.openCoach()
        settle()
        val coachBefore = stateAs<Coach>()

        model.requestTraining(TrainingChoice.REST)
        settle()
        val asking = stateAs<Coach>()
        model.cancelTraining()
        settle()
        val cancelled = stateAs<Coach>()
        model.requestTraining(TrainingChoice.REST)
        settle()
        model.confirmTraining()
        settle()
        val confirmed = stateAs<Coach>()
        val saved = repository.savedSeason()

        assertThat(asking.pendingTraining).isEqualTo(TrainingChoice.REST)
        assertThat(asking.view).isEqualTo(coachBefore.view)
        assertThat(cancelled).isEqualTo(coachBefore)
        assertThat(confirmed.pendingTraining).isNull()
        assertThat(confirmed.view).isEqualTo(presenter.coach(saved))
        assertThat(confirmed.view.trainingButtons()).noneMatch { button -> button.enabled() }
        assertThat(saved.training().pendingChoice()).contains(TrainingChoice.REST)
        assertThat(savedUserMoraleTenths()).isEqualTo(moraleBefore + REST_MORALE_TENTHS)
        assertThat(repository.saveAttemptCount).isEqualTo(1)
    }

    @ParameterizedTest
    @EnumSource(IgnoredCommand::class)
    fun unavailableChoicesAndCommandsFromAnotherScreenAreIgnoredAndDoNotSave(command: IgnoredCommand) {
        openHome(seasonInProgress())

        val expected = when (command) {
            IgnoredCommand.REQUEST_OF_A_BLOCKED_BUTTON -> requestWhileTheChoiceIsBlocked()
            IgnoredCommand.CONFIRMATION_WITHOUT_REQUEST -> confirmWithoutRequest()
            IgnoredCommand.COMMANDS_FROM_ANOTHER_SCREEN -> sendTrainingCommandsFromTheHome()
        }

        assertThat(state()).isEqualTo(expected.screen)
        assertThat(repository.saveAttemptCount).isEqualTo(expected.saves)
    }

    private fun requestWhileTheChoiceIsBlocked(): Outcome {
        model.openCoach()
        settle()
        model.requestTraining(TrainingChoice.REST)
        settle()
        model.confirmTraining()
        settle()
        val blocked = stateAs<Coach>()

        model.requestTraining(TrainingChoice.EXTRA_TRAINING)
        settle()
        model.confirmTraining()
        settle()

        return Outcome(blocked, repository.saveAttemptCount)
    }

    private fun confirmWithoutRequest(): Outcome {
        model.openCoach()
        settle()
        val coach = stateAs<Coach>()

        model.confirmTraining()
        settle()

        return Outcome(coach, 0)
    }

    private fun sendTrainingCommandsFromTheHome(): Outcome {
        val home = stateAs<Home>()

        model.requestTraining(TrainingChoice.EXTRA_TRAINING)
        model.confirmTraining()
        model.cancelTraining()
        settle()

        return Outcome(home, 0)
    }

    private fun savedUserMoraleTenths(): Int {
        val saved = repository.savedSeason()
        val userTeam = saved.league().userTeamName()
        return saved.morale().moraleOf(userTeam).valueTenths()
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

    private data class Outcome(val screen: LeagueScreenState, val saves: Int)
}

private fun trainingWorkerThreadFor(task: Runnable): Thread {
    val worker = Thread(task, WORKER_NAME)
    worker.isDaemon = true
    return worker
}
