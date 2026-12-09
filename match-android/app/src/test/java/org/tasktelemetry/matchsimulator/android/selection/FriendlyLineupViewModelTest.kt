package org.tasktelemetry.matchsimulator.android.selection

import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.asCoroutineDispatcher
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import org.tasktelemetry.matchsimulator.android.ExampleTeams
import org.tasktelemetry.matchsimulator.android.NaturalLineups
import org.tasktelemetry.matchsimulator.android.selection.FriendlyLineupState.Guided
import org.tasktelemetry.matchsimulator.coach.config.CoachConfig
import org.tasktelemetry.matchsimulator.coach.human.LineupLetter
import org.tasktelemetry.matchsimulator.coach.lineup.SideSelection
import org.tasktelemetry.matchsimulator.engine.MatchSide
import org.tasktelemetry.matchsimulator.engine.team.Role
import org.tasktelemetry.matchsimulator.league.presentation.LeaguePresenter

private const val SETTLE_SECONDS = 10L
private const val WORKER_NAME = "friendly-lineup-test-worker"
private const val OUT_OF_THE_LIST = 500
private const val AUTOMATIC_STYLE_INDEX = 0

@Timeout(120)
class FriendlyLineupViewModelTest {

    private val executor = Executors.newSingleThreadExecutor { task -> workerThreadFor(task) }
    private val worker = executor.asCoroutineDispatcher()
    private val lineupPresenter = LeaguePresenter.italian().lineupPresenter()
    private val model = FriendlyLineupViewModel(lineupPresenter, CoachConfig.defaults(), worker)
    private val homeTeam = GuidedTeam(ExampleTeams.home(), MatchSide.HOME)

    @AfterEach
    fun stopTheWorker() {
        executor.shutdownNow()
    }

    @Test
    fun withoutAGuidedTeamThereIsNoSheetAndTheMatchCanStartWithFreeSelections() {
        model.follow(null)
        model.openLineup()
        settle()

        val state = model.state.value
        assertThat(state.sheet()).isNull()
        assertThat(state.isReadyFor(null)).isTrue()
        assertThat(state.selections()).isEqualTo(MatchSelections.free())
    }

    @Test
    fun aGuidedTeamNeedsTheLineupBeforeThePlayStarts() {
        model.follow(homeTeam)
        settle()

        val state = model.state.value
        assertThat(state.isReadyFor(homeTeam)).isFalse()
        assertThat(state.sheet()).isNull()
    }

    @Test
    fun theSheetOpensEmptyOnTheGuidedTeamWithoutUnavailableNorYouthPlayers() {
        val guided = openSheet()

        val matchSquad = guided.desk.matchSquad()
        assertThat(matchSquad.squad()).isSameAs(homeTeam.squad)
        assertThat(matchSquad.unavailable()).isEmpty()
        assertThat(matchSquad.youth()).isEmpty()
        assertThat(guided.sheet()!!.teamName).isEqualTo(homeTeam.squad.name())
        assertThat(guided.view).isEqualTo(lineupPresenter.view(guided.desk))
        assertThat(guided.view.confirmEnabled()).isFalse()
        val players = guided.view.groups().flatMap { group -> group.players() }
        assertThat(players).allMatch { player -> player.selectable() && !player.youth() }
        assertThat(players).allMatch { player -> player.letter().isEmpty() }
    }

    @Test
    fun aChosenLetterAndATapAssignTheLetterToThePlayer() {
        val guided = openSheet()
        val keeperIndex = homeTeam.squad.players().indexOfFirst { it.role() == Role.GOALKEEPER }

        model.selectLetter(LineupLetter.GOALKEEPER)
        model.tapPlayer(keeperIndex)
        settle()

        val view = guidedState().view
        val keeper = view.groups().flatMap { group -> group.players() }.single { it.index() == keeperIndex }
        assertThat(keeper.letter()).isEqualTo("P")
        assertThat(view).isNotEqualTo(guided.view)
    }

    @Test
    fun theFormationCanBeChosenAndAFormationOutsideTheCatalogIsIgnored() {
        val guided = openSheet()
        val other = guided.view.formations().first { option -> !option.selected() }

        model.chooseFormation(OUT_OF_THE_LIST)
        model.chooseFormation(-1)
        settle()
        assertThat(guidedState().view).isEqualTo(guided.view)

        model.chooseFormation(other.index())
        settle()
        val selected = guidedState().view.formations().single { option -> option.selected() }
        assertThat(selected.index()).isEqualTo(other.index())
    }

    @Test
    fun theSheetOpensWithTheAutomaticStyleAndAStyleOutsideTheCatalogIsIgnored() {
        val guided = openSheet()
        assertThat(guided.view.styles().single { option -> option.selected() }.index())
            .isEqualTo(AUTOMATIC_STYLE_INDEX)

        model.chooseStyle(OUT_OF_THE_LIST)
        model.chooseStyle(-1)
        settle()

        assertThat(guidedState().view).isEqualTo(guided.view)
    }

    @Test
    fun theChosenStyleIsKeptUntilTheConfirmationAndPassedToTheSideSelection() {
        val guided = openSheet()
        val chosen = guided.view.styles().first { option -> !option.selected() }
        val expectedStyle = guided.desk.styleOptions()[chosen.index()]
        assignWholeLineup()

        model.chooseStyle(chosen.index())
        settle()
        assertThat(guidedState().view.styles().single { option -> option.selected() }.index())
            .isEqualTo(chosen.index())

        model.confirmLineup()
        settle()

        val confirmedDraft = model.state.value.selections().home.humanLineup().get()
        assertThat(confirmedDraft.style()).isEqualTo(expectedStyle)
    }

    @Test
    fun aPlayerOutsideTheListIsIgnored() {
        val guided = openSheet()

        model.tapPlayer(OUT_OF_THE_LIST)
        settle()

        assertThat(guidedState()).isEqualTo(guided)
    }

    @Test
    fun confirmingAnIncompleteLineupChangesNothing() {
        val guided = openSheet()

        model.confirmLineup()
        settle()

        assertThat(guidedState()).isEqualTo(guided)
        assertThat(model.state.value.isReadyFor(homeTeam)).isFalse()
    }

    @Test
    fun confirmingACompleteLineupClosesTheSheetAndMakesTheGuidedSideChosen() {
        openSheet()
        assignWholeLineup()

        model.confirmLineup()
        settle()

        val state = model.state.value
        assertThat(state.sheet()).isNull()
        assertThat(state.isReadyFor(homeTeam)).isTrue()
        val homeSelection = state.selections().home
        assertThat(homeSelection.humanLineup()).isPresent()
        assertThat(homeSelection.humanLineup().get().isComplete).isTrue()
        assertThat(homeSelection.unavailable()).isEmpty()
    }

    @Test
    fun theSideWithoutTheGuidedTeamKeepsAFreeSelection() {
        openSheet()
        assignWholeLineup()
        model.confirmLineup()
        settle()
        assertThat(model.state.value.selections().away).isEqualTo(SideSelection.free())

        val awayTeam = GuidedTeam(ExampleTeams.away(), MatchSide.AWAY)
        model.follow(awayTeam)
        model.openLineup()
        assignWholeLineup()
        model.confirmLineup()
        settle()

        val selections = model.state.value.selections()
        assertThat(selections.home).isEqualTo(SideSelection.free())
        assertThat(selections.away.humanLineup()).isPresent()
    }

    @Test
    fun changingTheGuidedTeamOrTheGuidedSideDiscardsTheConfirmedLineup() {
        openSheet()
        assignWholeLineup()
        model.confirmLineup()
        settle()
        val otherTeam = GuidedTeam(ExampleTeams.away(), MatchSide.HOME)
        val otherSide = GuidedTeam(homeTeam.squad, MatchSide.AWAY)

        model.follow(otherTeam)
        settle()
        assertThat(model.state.value.isReadyFor(otherTeam)).isFalse()
        assertThat(model.state.value.selections()).isEqualTo(MatchSelections.free())

        model.follow(homeTeam)
        settle()
        assertThat(model.state.value.isReadyFor(homeTeam)).isFalse()

        model.follow(otherSide)
        settle()
        assertThat(model.state.value.isReadyFor(otherSide)).isFalse()
    }

    @Test
    fun followingTheSameGuidedTeamAgainKeepsTheConfirmedLineup() {
        openSheet()
        assignWholeLineup()
        model.confirmLineup()
        settle()

        model.follow(homeTeam)
        settle()

        assertThat(model.state.value.isReadyFor(homeTeam)).isTrue()
    }

    @Test
    fun aConfirmationIsNotValidForADifferentGuidedTeamEvenBeforeTheChangeIsFollowed() {
        openSheet()
        assignWholeLineup()
        model.confirmLineup()
        settle()

        val otherSide = GuidedTeam(homeTeam.squad, MatchSide.AWAY)

        assertThat(model.state.value.isReadyFor(otherSide)).isFalse()
        assertThat(model.state.value.isReadyFor(null)).isFalse()
    }

    @Test
    fun openingTheSheetAgainRequiresANewConfirmationAndBackKeepsItUnconfirmed() {
        openSheet()
        assignWholeLineup()
        model.confirmLineup()
        settle()

        model.openLineup()
        settle()
        assertThat(model.state.value.isReadyFor(homeTeam)).isFalse()
        assertThat(guidedState().view.confirmEnabled()).isTrue()

        model.back()
        settle()
        assertThat(model.state.value.sheet()).isNull()
        assertThat(model.state.value.isReadyFor(homeTeam)).isFalse()
    }

    @Test
    fun commandsWithTheSheetClosedChangeNothing() {
        model.follow(homeTeam)
        settle()
        val closed = model.state.value

        model.selectLetter(LineupLetter.GOALKEEPER)
        model.tapPlayer(0)
        model.chooseFormation(0)
        model.chooseStyle(1)
        model.confirmLineup()
        model.back()
        settle()

        assertThat(model.state.value).isEqualTo(closed)
    }

    private fun openSheet(): Guided {
        model.follow(homeTeam)
        model.openLineup()
        settle()
        return guidedState()
    }

    private fun assignWholeLineup() {
        settle()
        val assignments = NaturalLineups.assignmentsOf(guidedState().desk)
        assignments.forEach { assignment ->
            model.selectLetter(assignment.second)
            model.tapPlayer(assignment.first)
        }
        settle()
    }

    private fun guidedState(): Guided {
        val current = model.state.value
        assertThat(current).isInstanceOf(Guided::class.java)
        return current as Guided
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
