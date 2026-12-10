package org.tasktelemetry.matchsimulator.android.league

import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.asCoroutineDispatcher
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.ChoosingTeam
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.Home
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.PlayerSheet
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.Start
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.TeamSheet
import org.tasktelemetry.matchsimulator.league.generation.LeagueFactory
import org.tasktelemetry.matchsimulator.league.presentation.LeaguePresenter
import org.tasktelemetry.matchsimulator.league.simulation.LeagueSimulator
import org.tasktelemetry.matchsimulator.league.simulation.UserMatchPlanner

private const val SETTLE_SECONDS = 10L
private const val WORKER_NAME = "team-choice-test-worker"
private const val SEED = 12345L
private const val FIRST_GROUP = 0
private const val SECOND_GROUP = 1
private const val OUTSIDE_THE_GROUPS = 1000

private fun workerThreadFor(task: Runnable): Thread {
    val worker = Thread(task, WORKER_NAME)
    worker.isDaemon = true
    return worker
}

@Timeout(120)
class TeamChoiceViewModelTest {

    private val executor = Executors.newSingleThreadExecutor { task -> workerThreadFor(task) }
    private val worker = executor.asCoroutineDispatcher()
    private val leagueFactory by lazy { LeagueFactory.standard() }
    private lateinit var repository: InMemorySeasonRepository
    private lateinit var model: LeagueViewModel

    @BeforeEach
    fun openTheTeamChoice() {
        repository = InMemorySeasonRepository()
        val newLeagues = NewLeagueFactory(leagueFactory) { SEED }
        val simulator = LeagueSimulator.standard()
        val presenter = LeaguePresenter.italian()
        val planner = UserMatchPlanner.standard()
        val progression = progressionClosingRoundsWith(simulator::playRound)
        model = LeagueViewModel(repository, newLeagues, progression, presenter, planner, worker)
        model.start(LeagueStart.BUNDLED)
        model.finishGenerationIntro()
        settle()
    }

    @AfterEach
    fun stopTheWorker() {
        executor.shutdownNow()
    }

    @Nested
    @Timeout(120)
    inner class TabsOfTheSeries {

        @Test
        fun theChoiceOffersMoreThanOneSeries() {
            assertThat(choosing().choice.groups().size).isGreaterThan(1)
        }

        @Test
        fun theChoiceOpensOnTheFirstTabWithNoTeamSelected() {
            val opened = choosing()

            assertThat(opened.selectedGroup).isEqualTo(FIRST_GROUP)
            assertThat(opened.selectedTeam).isNull()
        }

        @Test
        fun selectingATabShowsThatSeries() {
            model.selectTeamGroup(SECOND_GROUP)
            settle()

            assertThat(choosing().selectedGroup).isEqualTo(SECOND_GROUP)
        }

        @Test
        fun changingTabKeepsTheSelectedTeam() {
            val selected = teamOfGroup(FIRST_GROUP)
            model.selectTeam(selected)

            model.selectTeamGroup(SECOND_GROUP)
            settle()

            assertThat(choosing().selectedTeam).isEqualTo(selected)
            assertThat(choosing().selectedGroup).isEqualTo(SECOND_GROUP)
        }

        @Test
        fun aTeamOfAnotherTabCanBeSelected() {
            val other = teamOfGroup(SECOND_GROUP)
            model.selectTeamGroup(SECOND_GROUP)

            model.selectTeam(other)
            settle()

            assertThat(choosing().selectedTeam).isEqualTo(other)
        }

        @Test
        fun aTabOutsideTheSeriesIsIgnored() {
            val before = choosing()

            model.selectTeamGroup(OUTSIDE_THE_GROUPS)
            model.selectTeamGroup(-1)
            settle()

            assertThat(state()).isEqualTo(before)
        }

        @Test
        fun backFromTheTeamDetailReopensTheSameTab() {
            model.selectTeamGroup(SECOND_GROUP)
            val inspected = teamOfGroup(SECOND_GROUP)
            model.openTeamDetail(inspected)
            settle()
            assertThat((stateAs<TeamSheet>().returnTo as ChoosingTeam).selectedGroup).isEqualTo(SECOND_GROUP)

            model.back()
            settle()

            assertThat(choosing().selectedGroup).isEqualTo(SECOND_GROUP)
        }

        @Test
        fun backFromThePlayerAndFromTheTeamDetailReopensTheSameTab() {
            model.selectTeamGroup(SECOND_GROUP)
            model.openTeamDetail(teamOfGroup(SECOND_GROUP))
            settle()
            val firstPlayer = stateAs<TeamSheet>().squad.groups().first().players().first()
            model.openPlayer(firstPlayer.index())
            settle()
            assertThat(((stateAs<PlayerSheet>().returnTo as TeamSheet).returnTo as ChoosingTeam).selectedGroup).isEqualTo(SECOND_GROUP)

            model.back()
            model.back()
            settle()

            assertThat(choosing().selectedGroup).isEqualTo(SECOND_GROUP)
        }

        @Test
        fun choosingTheTeamOfTheDetailReopensTheSameTabWithTheTeamSelected() {
            model.selectTeamGroup(SECOND_GROUP)
            val inspected = teamOfGroup(SECOND_GROUP)
            model.openTeamDetail(inspected)
            settle()

            model.chooseSheetTeam()
            settle()

            assertThat(choosing().selectedGroup).isEqualTo(SECOND_GROUP)
            assertThat(choosing().selectedTeam).isEqualTo(inspected)
        }
    }

    @Nested
    @Timeout(120)
    inner class ConfirmationOfTheTeam {

        @Test
        fun askingForTheConfirmationOpensTheWindowAndStartsNothing() {
            val selected = teamOfGroup(FIRST_GROUP)
            model.selectTeam(selected)

            model.requestTeamConfirmation()
            settle()

            val asking = choosing()
            assertThat(asking.confirmationRequested).isTrue()
            assertThat(asking.selectedTeam).isEqualTo(selected)
            assertThat(repository.saveAttemptCount).isZero()
        }

        @Test
        fun askingForTheConfirmationWithoutASelectedTeamDoesNothing() {
            val before = choosing()

            model.requestTeamConfirmation()
            settle()

            assertThat(state()).isEqualTo(before)
        }

        @Test
        fun cancellingClosesTheWindowAndKeepsTheSelectionAndTheTab() {
            val selected = teamOfGroup(SECOND_GROUP)
            model.selectTeamGroup(SECOND_GROUP)
            model.selectTeam(selected)
            model.requestTeamConfirmation()

            model.cancelTeamConfirmation()
            settle()

            val back = choosing()
            assertThat(back.confirmationRequested).isFalse()
            assertThat(back.selectedTeam).isEqualTo(selected)
            assertThat(back.selectedGroup).isEqualTo(SECOND_GROUP)
            assertThat(repository.saveAttemptCount).isZero()
        }

        @Test
        fun confirmingStartsTheSeasonWithTheSelectedTeam() {
            val selected = teamOfGroup(SECOND_GROUP)
            model.selectTeamGroup(SECOND_GROUP)
            model.selectTeam(selected)
            model.requestTeamConfirmation()

            model.confirmTeam()
            settle()

            assertThat(stateAs<Home>().home.teamName()).isEqualTo(selected)
            assertThat(repository.savedSeason().league().userTeamName()).isEqualTo(selected)
        }

        @Test
        fun confirmingTwiceInARowStartsTheSeasonOnce() {
            val selected = teamOfGroup(FIRST_GROUP)
            model.selectTeam(selected)
            model.requestTeamConfirmation()

            model.confirmTeam()
            model.confirmTeam()
            settle()

            assertThat(stateAs<Home>().home.teamName()).isEqualTo(selected)
            assertThat(repository.saveAttemptCount).isEqualTo(1)
        }

        @Test
        fun backWithTheWindowOpenClosesTheWindowAndStaysOnTheChoice() {
            val selected = teamOfGroup(FIRST_GROUP)
            model.selectTeam(selected)
            model.requestTeamConfirmation()
            settle()

            model.back()
            settle()

            val back = choosing()
            assertThat(back.confirmationRequested).isFalse()
            assertThat(back.selectedTeam).isEqualTo(selected)
        }

        @Test
        fun backWithTheWindowClosedLeavesTheChoice() {
            model.selectTeam(teamOfGroup(FIRST_GROUP))
            model.requestTeamConfirmation()
            model.back()
            settle()

            model.back()
            settle()

            assertThat(state()).isEqualTo(Start(saveAvailable = false, pendingOverwrite = null))
        }

        @Test
        fun theConfirmationCommandsAreIgnoredOutsideTheChoice() {
            model.selectTeam(teamOfGroup(FIRST_GROUP))
            model.confirmTeam()
            settle()
            val home = state()

            model.requestTeamConfirmation()
            model.cancelTeamConfirmation()
            model.selectTeamGroup(SECOND_GROUP)
            settle()

            assertThat(state()).isEqualTo(home)
        }
    }

    private fun teamOfGroup(index: Int): String =
        choosing().choice.groups()[index].teams().first().teamName()

    private fun choosing(): ChoosingTeam = stateAs()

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
