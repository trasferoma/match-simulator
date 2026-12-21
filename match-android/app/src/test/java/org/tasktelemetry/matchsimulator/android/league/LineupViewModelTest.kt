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
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.Lineup
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.PlayerSheet
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.NextMatch
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.Playing
import org.tasktelemetry.matchsimulator.coach.human.LineupDraft
import org.tasktelemetry.matchsimulator.coach.human.LineupLetter
import org.tasktelemetry.matchsimulator.engine.state.Score
import org.tasktelemetry.matchsimulator.engine.team.Player
import org.tasktelemetry.matchsimulator.engine.team.Role
import org.tasktelemetry.matchsimulator.league.availability.Absence
import org.tasktelemetry.matchsimulator.league.availability.AbsenceCause
import org.tasktelemetry.matchsimulator.league.availability.Absences
import org.tasktelemetry.matchsimulator.league.generation.LeagueFactory
import org.tasktelemetry.matchsimulator.league.model.Season
import org.tasktelemetry.matchsimulator.league.presentation.LeaguePresenter
import org.tasktelemetry.matchsimulator.league.presentation.SquadGroupView
import org.tasktelemetry.matchsimulator.league.presentation.SquadPlayerView
import org.tasktelemetry.matchsimulator.league.simulation.LeagueSimulator
import org.tasktelemetry.matchsimulator.league.simulation.UserMatchPlanner

private const val SETTLE_SECONDS = 10L
private const val WORKER_NAME = "lineup-test-worker"
private const val SEED = 12345L
private const val OPENING_FORMATION = "4-4-2"
private const val WIDER_MIDFIELD_FORMATION = "3-5-2"
private const val UNAVAILABLE_TEXT = "Il giocatore non è disponibile"
private const val OUT_OF_THE_LIST = 500
private const val ABSENCE_RETURN_ROUND = 3
private const val AUTOMATIC_STYLE_INDEX = 0

@Timeout(120)
class LineupViewModelTest {

    private val executor = Executors.newSingleThreadExecutor { task -> workerThreadFor(task) }
    private val worker = executor.asCoroutineDispatcher()
    private val bundledLeague by lazy { LeagueFactory.standard().bundled() }
    private lateinit var repository: InMemorySeasonRepository
    private lateinit var model: LeagueViewModel

    @AfterEach
    fun stopTheWorker() {
        executor.shutdownNow()
    }

    @Test
    fun theLineupOpensEmptyFromTheNextMatchInTheOpeningFormation() {
        newModel(seasonWithUser())

        val lineup = openLineup()

        val expectedView = LeaguePresenter.italian().lineupPresenter().view(lineup.desk)
        assertThat(lineup.view).isEqualTo(expectedView)
        assertThat(lineup.view.confirmEnabled()).isFalse()
        assertThat(lineup.view.notice()).isEmpty()
        assertThat(lineup.view.formations().single { option -> option.selected() }.label())
            .isEqualTo(OPENING_FORMATION)
    }

    @Test
    fun backFromTheLineupReturnsToTheNextMatchWithTheLineupNotReady() {
        newModel(seasonWithUser())
        openLineup()

        model.back()
        settle()

        val nextMatch = stateAs<NextMatch>()
        assertThat(nextMatch.home.lineupReady()).isFalse()
        assertThat(nextMatch.home.lineupLine()).isEqualTo("Formazione da completare")
    }

    @Test
    fun aTapWithoutAChosenLetterAssignsTheLetterOfThePlayerRole() {
        newModel(seasonWithUser())
        val lineup = openLineup()
        val keeperIndex = lineup.desk.matchSquad().squad().players().indexOfFirst { it.role() == Role.GOALKEEPER }

        model.tapPlayer(keeperIndex)
        settle()

        val view = stateAs<Lineup>().view
        assertThat(playerAt(view.groups(), keeperIndex).letter()).isEqualTo("P")
        assertThat(view.notice()).isEmpty()
    }

    @Test
    fun aChosenLetterAndATapAssignTheLetterUpdateTheCountAndClearTheChoice() {
        newModel(seasonWithUser())
        val lineup = openLineup()
        val keeperIndex = lineup.desk.matchSquad().squad().players().indexOfFirst { it.role() == Role.GOALKEEPER }

        model.selectLetter(LineupLetter.GOALKEEPER)
        model.tapPlayer(keeperIndex)
        settle()

        val view = stateAs<Lineup>().view
        assertThat(playerAt(view.groups(), keeperIndex).letter()).isEqualTo("P")
        val keeperButton = view.buttons().single { button -> button.letter() == LineupLetter.GOALKEEPER }
        assertThat(keeperButton.label()).isEqualTo("P 1/1")
        assertThat(view.buttons()).noneMatch { button -> button.selected() }
    }

    @Test
    fun theChosenLetterStaysSelectedWhilePlacesRemainAndIsClearedAtTheLastOne() {
        newModel(seasonWithUser())
        val lineup = openLineup()
        val defenders = lineup.desk.matchSquad().squad().players().withIndex()
            .filter { indexed -> indexed.value.role() == Role.DEFENDER }
            .map { indexed -> indexed.index }

        model.selectLetter(LineupLetter.DEFENDER)
        defenders.take(3).forEach { index -> model.tapPlayer(index) }
        settle()

        val whilePlacesRemain = stateAs<Lineup>().view.buttons().single { it.letter() == LineupLetter.DEFENDER }
        assertThat(whilePlacesRemain.label()).isEqualTo("D 3/4")
        assertThat(whilePlacesRemain.selected()).isTrue()
        assertThat(whilePlacesRemain.enabled()).isTrue()

        model.tapPlayer(defenders[3])
        settle()

        val afterTheLast = stateAs<Lineup>().view
        assertThat(afterTheLast.buttons()).noneMatch { button -> button.selected() }
        assertThat(afterTheLast.buttons().single { it.letter() == LineupLetter.DEFENDER }.enabled()).isFalse()
    }

    @Test
    fun aCompleteLineupCanBeConfirmedAndMakesTheLineupReadyAndSaved() {
        newModel(seasonWithUser())
        val lineup = openLineup()
        assignWholeLineup(lineup)
        assertThat(stateAs<Lineup>().view.confirmEnabled()).isTrue()

        model.confirmLineup()
        settle()

        val nextMatch = stateAs<NextMatch>()
        assertThat(nextMatch.home.lineupReady()).isTrue()
        assertThat(nextMatch.home.lineupLine()).isEqualTo("Formazione: $OPENING_FORMATION")
        assertThat(repository.savedSeason().userLineup()).isPresent()
    }

    @Test
    fun confirmingAnIncompleteLineupChangesNothing() {
        newModel(seasonWithUser())
        val lineup = openLineup()

        model.confirmLineup()
        settle()

        assertThat(state()).isEqualTo(lineup)
        assertThat(repository.savedCount).isEqualTo(0)
    }

    @Test
    fun changingTheFormationKeepsTheLettersAndClearsTheChosenLetter() {
        newModel(seasonWithUser())
        val lineup = openLineup()
        val wider = lineup.view.formations().single { option -> option.label() == WIDER_MIDFIELD_FORMATION }

        model.selectLetter(LineupLetter.DEFENDER)
        model.chooseFormation(wider.index())
        settle()

        val view = stateAs<Lineup>().view
        assertThat(view.buttons()).noneMatch { button -> button.selected() }
        assertThat(view.buttons().single { it.letter() == LineupLetter.DEFENDER }.label()).isEqualTo("D 0/3")
        assertThat(view.buttons().single { it.letter() == LineupLetter.MIDFIELDER }.label()).isEqualTo("C 0/5")
    }

    @Test
    fun aFormationOutsideTheCatalogIsIgnored() {
        newModel(seasonWithUser())
        val lineup = openLineup()

        model.chooseFormation(OUT_OF_THE_LIST)
        model.chooseFormation(-1)
        settle()

        assertThat(state()).isEqualTo(lineup)
    }

    @Test
    fun theLineupOpensWithTheAutomaticStyleSelected() {
        newModel(seasonWithUser())

        val styles = openLineup().view.styles()

        assertThat(styles.single { option -> option.selected() }.index()).isEqualTo(AUTOMATIC_STYLE_INDEX)
    }

    @Test
    fun aStyleOutsideTheCatalogIsIgnored() {
        newModel(seasonWithUser())
        val lineup = openLineup()

        model.chooseStyle(OUT_OF_THE_LIST)
        model.chooseStyle(-1)
        settle()

        assertThat(state()).isEqualTo(lineup)
    }

    @Test
    fun theChosenStyleIsKeptUntilTheConfirmationAndDeliveredInTheConfirmedDraft() {
        newModel(seasonWithUser())
        val lineup = openLineup()
        val chosen = lineup.view.styles().first { option -> !option.selected() }
        val expectedStyle = lineup.desk.styleOptions()[chosen.index()]
        assignWholeLineup(lineup)

        model.chooseStyle(chosen.index())
        settle()
        assertThat(stateAs<Lineup>().view.styles().single { option -> option.selected() }.index())
            .isEqualTo(chosen.index())

        model.confirmLineup()
        settle()

        assertThat(repository.savedSeason().userLineup().get().style()).isEqualTo(expectedStyle)
    }

    @Test
    fun aPlayerOutsideTheListIsIgnored() {
        newModel(seasonWithUser())
        val lineup = openLineup()

        model.tapPlayer(OUT_OF_THE_LIST)
        settle()

        assertThat(state()).isEqualTo(lineup)
    }

    @Test
    fun anUnavailablePlayerIsShownDisabledAndRefusedWhenTapped() {
        val unavailableIndex = 0
        newModel(seasonWithAnInjuredPlayerAt(unavailableIndex))
        val lineup = openLineup()
        val unavailable = lineup.desk.playerAt(unavailableIndex)
        val shown = playerAt(lineup.view.groups(), unavailableIndex)
        assertThat(shown.selectable()).isFalse()
        assertThat(shown.statusLabel()).isNotBlank()

        model.selectLetter(LineupLetter.of(unavailable.role()))
        model.tapPlayer(unavailableIndex)
        settle()

        val view = stateAs<Lineup>().view
        assertThat(view.notice()).isEqualTo(UNAVAILABLE_TEXT)
        assertThat(playerAt(view.groups(), unavailableIndex).letter()).isEmpty()
    }

    @Test
    fun theDetailOfAnUnavailablePlayerShowsTheReasonAndBackReturnsToTheSameLineupDraft() {
        val unavailableIndex = 0
        newModel(seasonWithAnInjuredPlayerAt(unavailableIndex))
        val lineup = openLineup()
        val keeperIndex = lineup.desk.matchSquad().squad().players().indexOfFirst { it.role() == Role.GOALKEEPER }
        model.selectLetter(LineupLetter.GOALKEEPER)
        model.tapPlayer(keeperIndex)
        settle()
        val draftBefore = stateAs<Lineup>()

        model.openLineupPlayer(unavailableIndex)
        settle()

        val detail = stateAs<PlayerSheet>()
        assertThat(detail.player.statusLine()).isEqualTo("infortunato: 2 giornate")
        assertThat(detail.returnTo).isEqualTo(draftBefore)

        model.back()
        settle()

        assertThat(state()).isEqualTo(draftBefore)
    }

    @Test
    fun theDetailOfAnAvailablePlayerHasNoStatusAndAPlayerOutsideTheListOpensNothing() {
        newModel(seasonWithUser())
        val lineup = openLineup()

        model.openLineupPlayer(OUT_OF_THE_LIST)
        settle()
        assertThat(state()).isEqualTo(lineup)

        model.openLineupPlayer(0)
        settle()
        assertThat(stateAs<PlayerSheet>().player.statusLine()).isEmpty()
    }

    @Test
    fun backFromTheLineupKeepsTheUnconfirmedDraftForTheNextOpening() {
        newModel(seasonWithUser())
        val lineup = openLineup()
        val keeperIndex = lineup.desk.matchSquad().squad().players().indexOfFirst { it.role() == Role.GOALKEEPER }
        model.selectLetter(LineupLetter.GOALKEEPER)
        model.tapPlayer(keeperIndex)
        settle()

        model.back()
        model.openLineup()
        settle()

        val reopened = stateAs<Lineup>().view
        assertThat(playerAt(reopened.groups(), keeperIndex).letter()).isEqualTo("P")
        assertThat(repository.savedCount).isEqualTo(0)
    }

    @Test
    fun aConfirmedLineupIsNotReplacedByTheDraftParkedBeforeIt() {
        newModel(seasonWithUser())
        val lineup = openLineup()
        model.back()
        model.openLineup()
        settle()
        assignWholeLineup(stateAs<Lineup>())
        model.confirmLineup()
        model.openLineup()
        settle()

        val reopened = stateAs<Lineup>()
        assertThat(reopened.view.confirmEnabled()).isTrue()
        assertThat(reopened.desk.draft()).isEqualTo(repository.savedSeason().userLineup().get())
        assertThat(lineup.desk.draft()).isNotEqualTo(reopened.desk.draft())
    }

    @Test
    fun theConfirmedLineupIsRememberedAfterTheRound() {
        newModel(seasonWithUser())
        val lineup = openLineup()
        assignWholeLineup(lineup)
        model.confirmLineup()
        model.play()
        settle()
        val playing = stateAs<Playing>()

        model.finishMatch(playing.matchKey, summaryOf(Score(1, 0)))
        model.leaveResult()
        settle()

        assertThat(stateAs<Home>().home.lineupReady()).isTrue()
        model.openNextMatch()
        model.openLineup()
        settle()
        assertThat(stateAs<Lineup>().view.confirmEnabled()).isTrue()
    }

    @Test
    fun playWithoutARememberedLineupDoesNotStartTheMatch() {
        newModel(seasonWithUser())
        model.continueSaved()
        model.openNextMatch()

        model.play()
        settle()

        val nextMatch = stateAs<NextMatch>()
        assertThat(nextMatch.home.lineupReady()).isFalse()
        assertThat(nextMatch.home.lineupLine()).isEqualTo("Formazione da completare")
    }

    @Test
    fun playWithARememberedStarterNowInjuredDoesNotStartTheMatchNorReplaceHimAndAsksToRedoTheLineup() {
        newModel(seasonWithARememberedStarterInjured())
        model.continueSaved()
        model.openNextMatch()

        model.play()
        settle()

        val nextMatch = stateAs<NextMatch>()
        assertThat(nextMatch.home.lineupReady()).isFalse()
        assertThat(nextMatch.home.lineupLine()).isEqualTo("Correggi la formazione")
    }

    @Test
    fun anInjuredRememberedStarterFreesOnlyHisLetterAndNobodyReceivesItByItself() {
        val saved = seasonRememberingAnInjuredStarterOf(Role.DEFENDER)
        val remembered = saved.userLineup().get()
        val injured = starterOf(remembered, Role.DEFENDER)
        newModel(saved)

        val lineup = openLineup()

        val draft = lineup.desk.draft()
        assertThat(draft.formation()).isEqualTo(remembered.formation())
        assertThat(draft.letters()).isEqualTo(remembered.without(listOf(injured)).letters())
        assertThat(draft.assignedOf(LineupLetter.DEFENDER)).isEqualTo(draft.requiredOf(LineupLetter.DEFENDER) - 1)
        val defenderButton = lineup.view.buttons().single { button -> button.letter() == LineupLetter.DEFENDER }
        assertThat(defenderButton.label()).isEqualTo("D 3/4")
        assertThat(defenderButton.enabled()).isTrue()
        assertThat(lineup.view.confirmEnabled()).isFalse()
        assertThat(lineup.desk.completeDraft()).isEmpty()
        val injuredLine = playerAt(lineup.view.groups(), lineup.desk.matchSquad().squad().players().indexOf(injured))
        assertThat(injuredLine.selectable()).isFalse()
        assertThat(injuredLine.letter()).isEmpty()
    }

    @Test
    fun anInjuredRememberedReserveFreesOnlyHisLetterAndTheLineupCannotBeConfirmedUntilSomeoneTakesIt() {
        val saved = seasonRememberingAnInjuredReserve()
        val remembered = saved.userLineup().get()
        val injured = reserveOf(remembered)
        newModel(saved)

        val lineup = openLineup()

        val draft = lineup.desk.draft()
        assertThat(draft.letters()).isEqualTo(remembered.without(listOf(injured)).letters())
        val reserveButton = lineup.view.buttons().single { button -> button.letter() == LineupLetter.RESERVE }
        assertThat(reserveButton.label()).isEqualTo("R 3/4")
        assertThat(reserveButton.enabled()).isTrue()
        assertThat(lineup.view.confirmEnabled()).isFalse()
        assertThat(lineup.desk.completeDraft()).isEmpty()
    }

    @Test
    fun theParkedDraftDoesNotBringBackTheLetterOfTheInjuredStarterAndConfirmingTheRedoneLineupEnablesPlay() {
        val saved = seasonRememberingAnInjuredStarterOf(Role.DEFENDER)
        val remembered = saved.userLineup().get()
        val injured = starterOf(remembered, Role.DEFENDER)
        newModel(saved)
        val lineup = openLineup()
        model.confirmLineup()
        settle()
        assertThat(state()).isEqualTo(lineup)
        assertThat(repository.savedCount).isEqualTo(0)

        model.back()
        model.openLineup()
        settle()

        val reopened = stateAs<Lineup>()
        assertThat(reopened.desk.draft().letters()).isEqualTo(remembered.without(listOf(injured)).letters())
        val players = reopened.desk.matchSquad().squad().players()
        val replacementIndex = players.indices.first { index ->
            val player = players[index]
            reopened.desk.draft().letterOf(player).isEmpty && !reopened.desk.isUnavailable(player)
        }
        model.selectLetter(LineupLetter.DEFENDER)
        model.tapPlayer(replacementIndex)
        settle()
        assertThat(stateAs<Lineup>().view.confirmEnabled()).isTrue()

        model.confirmLineup()
        settle()

        val nextMatch = stateAs<NextMatch>()
        assertThat(nextMatch.home.lineupReady()).isTrue()
        val savedLineup = repository.savedSeason().userLineup().get()
        assertThat(savedLineup.letterOf(injured)).isEmpty()
        assertThat(savedLineup.letterOf(players[replacementIndex])).contains(LineupLetter.DEFENDER)
        assertThat(savedLineup.letters()).hasSize(remembered.letters().size)
        assertThat(repository.savedCount).isEqualTo(1)
    }

    private fun seasonRememberingAnInjuredStarterOf(role: Role): Season {
        val userTeam = bundledLeague.groups().first().teamNames().first()
        val league = bundledLeague.withUserTeam(userTeam)
        val draft = NaturalLineups.draftFor(league.teamNamed(userTeam).squad())
        val starter = starterOf(draft, role)
        val absence = Absence(AbsenceCause.INJURED, ABSENCE_RETURN_ROUND)
        val absences = Absences.none().with(league.idOf(userTeam, starter.name()), absence)
        return Season(league, emptyList(), absences, draft)
    }

    private fun seasonRememberingAnInjuredReserve(): Season {
        val userTeam = bundledLeague.groups().first().teamNames().first()
        val league = bundledLeague.withUserTeam(userTeam)
        val draft = NaturalLineups.draftFor(league.teamNamed(userTeam).squad())
        val reserve = reserveOf(draft)
        val absence = Absence(AbsenceCause.INJURED, ABSENCE_RETURN_ROUND)
        val absences = Absences.none().with(league.idOf(userTeam, reserve.name()), absence)
        return Season(league, emptyList(), absences, draft)
    }

    private fun reserveOf(draft: LineupDraft): Player =
        draft.letters().entries.first { entry -> entry.value == LineupLetter.RESERVE }.key

    private fun starterOf(draft: LineupDraft, role: Role): Player =
        draft.letters().entries.first { entry -> entry.value == LineupLetter.of(role) }.key

    private fun seasonWithARememberedStarterInjured(): Season {
        val userTeam = bundledLeague.groups().first().teamNames().first()
        val league = bundledLeague.withUserTeam(userTeam)
        val draft = NaturalLineups.draftFor(league.teamNamed(userTeam).squad())
        val starter = draft.letters().entries.first { entry -> entry.value != LineupLetter.RESERVE }.key
        val absence = Absence(AbsenceCause.INJURED, ABSENCE_RETURN_ROUND)
        val absences = Absences.none().with(league.idOf(userTeam, starter.name()), absence)
        return Season(league, emptyList(), absences, draft)
    }

    private fun assignWholeLineup(lineup: Lineup) {
        val assignments = NaturalLineups.assignmentsOf(lineup.desk)
        assignments.forEach { assignment ->
            model.selectLetter(assignment.second)
            model.tapPlayer(assignment.first)
        }
        settle()
    }

    private fun playerAt(groups: List<SquadGroupView>, index: Int): SquadPlayerView =
        groups.flatMap { group -> group.players() }.single { player -> player.index() == index }

    private fun seasonWithUser(absences: Absences = Absences.none()): Season {
        val userTeam = bundledLeague.groups().first().teamNames().first()
        val league = bundledLeague.withUserTeam(userTeam)
        return Season(league, emptyList(), absences)
    }

    private fun seasonWithAnInjuredPlayerAt(index: Int): Season {
        val userTeam = bundledLeague.groups().first().teamNames().first()
        val injured = bundledLeague.teamNamed(userTeam).squad().players()[index]
        val absence = Absence(AbsenceCause.INJURED, ABSENCE_RETURN_ROUND)
        val absences = Absences.none().with(bundledLeague.idOf(userTeam, injured.name()), absence)
        return seasonWithUser(absences)
    }

    private fun newModel(saved: Season) {
        repository = InMemorySeasonRepository(saved)
        val newLeagues = NewLeagueFactory(LeagueFactory.standard()) { SEED }
        val simulator = LeagueSimulator.standard()
        val presenter = LeaguePresenter.italian()
        val planner = UserMatchPlanner.standard()
        val progression = progressionClosingRoundsWith(simulator::playRound)
        model = LeagueViewModel(repository, newLeagues, progression, presenter, planner, worker)
    }

    private fun openLineup(): Lineup {
        model.continueSaved()
        model.openNextMatch()
        model.openLineup()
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
