package org.tasktelemetry.matchsimulator.android.league

import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.asCoroutineDispatcher
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.ChoosingTeam
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.Home
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.MatchRatingsSheet
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.PlayerSheet
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.Playing
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.SeasonSummary
import org.tasktelemetry.matchsimulator.engine.state.Score
import org.tasktelemetry.matchsimulator.engine.team.Role
import org.tasktelemetry.matchsimulator.league.generation.LeagueFactory
import org.tasktelemetry.matchsimulator.league.model.Season
import org.tasktelemetry.matchsimulator.league.presentation.LeaguePresenter
import org.tasktelemetry.matchsimulator.league.presentation.NegotiationView
import org.tasktelemetry.matchsimulator.league.presentation.RenewalResponseView
import org.tasktelemetry.matchsimulator.league.presentation.SquadPlayerView
import org.tasktelemetry.matchsimulator.league.simulation.UserMatchPlanner
import org.tasktelemetry.matchsimulator.summary.MatchRatings
import org.tasktelemetry.matchsimulator.summary.PlayerRating

private const val FULL_MATCH_MINUTES = 90
private const val RATING_TENTHS = 65
private const val SETTLE_SECONDS = 20L
private const val WORKER_NAME = "contract-test-worker"
private const val SEED = 12345L
private const val ANY_YEARS = 1
private const val ANY_AMOUNT_THOUSANDS = 1000

@Timeout(120)
class ContractViewModelTest {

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
    fun signingFromTheSheetOfAnExpiringPlayerSavesTheRenewalAndReopensTheSheetWithTheAnswer() {
        openHome(seasonWithEconomyInProgress())
        val index = indexOfAPlayerWith(expiringContract = true)
        val expectedAnswer = answerOfSigningOnACopyOfTheSavedSeason(index)
        val sheetBefore = openSheetOf(index)

        signAtTheRequestOfTheOpenSheet()
        settle()
        val sheetAfter = stateAs<PlayerSheet>()

        assertThat(sheetBefore.player.negotiation().offerEnabled()).isTrue()
        assertThat(sheetAfter.renewalResponse).isEqualTo(expectedAnswer)
        assertThat(sheetAfter.player.negotiation()).isEqualTo(NegotiationView.none())
        assertThat(sheetAfter.player.contract().expiryLine()).isNotEqualTo(sheetBefore.player.contract().expiryLine())
        assertThat(sheetAfter.returnTo).isEqualTo(sheetBefore.returnTo)
        assertThat(sheetAfter.rosterIndex).isEqualTo(index)
        assertThat(repository.saveAttemptCount).isEqualTo(1)
        assertThat(agreedRenewalOf(repository.savedSeason(), sheetAfter.player.name())).isTrue()
    }

    @Test
    fun theSignedRenewalLeavesTheCurrentSalaryUntouched() {
        openHome(seasonWithEconomyInProgress())
        val index = indexOfAPlayerWith(expiringContract = true)
        val sheetBefore = openSheetOf(index)

        signAtTheRequestOfTheOpenSheet()
        settle()
        val sheetAfter = stateAs<PlayerSheet>()

        assertThat(sheetAfter.player.contract().contractLine()).isEqualTo(sheetBefore.player.contract().contractLine())
    }

    @Test
    fun anAlreadyRenewedPlayerGetsTheAnswerWithoutChangingTheContract() {
        openHome(seasonWithEconomyInProgress())
        val index = indexOfAPlayerWith(expiringContract = true)
        val negotiation = openSheetOf(index).player.negotiation()
        val years = negotiation.selectedYears()
        val request = requestOf(negotiation)
        signAtTheRequestOfTheOpenSheet()
        settle()
        val signed = stateAs<PlayerSheet>()
        val expectedAnswer = answerOfSigningTwiceOnACopyOfTheSavedSeason(index, years, request)

        model.offerRenewal(years, request)
        settle()
        val again = stateAs<PlayerSheet>()

        assertThat(again.renewalResponse).isEqualTo(expectedAnswer)
        assertThat(again.renewalResponse).isNotEqualTo(signed.renewalResponse)
        assertThat(again.player).isEqualTo(signed.player)
    }

    @Test
    fun aPlayerWhoseContractIsNotExpiringGetsTheAnswerAndNoRenewal() {
        openHome(seasonWithEconomyInProgress())
        val index = indexOfAPlayerWith(expiringContract = false)
        val saved = repository.savedSeason()
        val expectedAnswer = presenter.offerRenewal(saved, index, ANY_YEARS, ANY_AMOUNT_THOUSANDS).text()
        val sheetBefore = openSheetOf(index)

        model.offerRenewal(ANY_YEARS, ANY_AMOUNT_THOUSANDS)
        settle()
        val sheetAfter = stateAs<PlayerSheet>()

        assertThat(sheetBefore.player.negotiation()).isEqualTo(NegotiationView.none())
        assertThat(sheetAfter.renewalResponse).isEqualTo(expectedAnswer)
        assertThat(sheetAfter.player).isEqualTo(sheetBefore.player)
        assertThat(agreedRenewalOf(repository.savedSeason(), sheetAfter.player.name())).isFalse()
    }

    @Test
    fun theSheetOfAnotherTeamPlayerIgnoresTheCommand() {
        openHome(seasonWithEconomyInProgress())
        val rival = rivalTeamName()
        model.openStandings()
        model.openTeamDetail(rival)
        settle()
        model.openPlayer(firstRosterIndexOfTheOpenSquad())
        settle()
        val sheet = stateAs<PlayerSheet>()

        model.offerRenewal(ANY_YEARS, ANY_AMOUNT_THOUSANDS)
        settle()

        assertThat(sheet.rosterIndex).isNull()
        assertThat(state()).isSameAs(sheet)
        assertThat(repository.saveAttemptCount).isZero()
    }

    @Test
    fun outsideThePlayerSheetTheCommandIsIgnored() {
        val home = openHome(seasonWithEconomyInProgress())

        model.offerRenewal(ANY_YEARS, ANY_AMOUNT_THOUSANDS)
        settle()

        assertThat(state()).isSameAs(home)
        assertThat(repository.saveAttemptCount).isZero()
    }

    @Test
    fun theFirstSeasonOfANewLeagueStartsWithTheEconomyOpen() {
        repository = InMemorySeasonRepository()
        model = newModel(quietPastProgression())
        model.start(LeagueStart.BUNDLED)
        settle()
        val choosing = stateAs<ChoosingTeam>()
        val selected = choosing.choice.groups().first().teams().first().teamName()

        model.selectTeam(selected)
        model.requestTeamConfirmation()
        model.confirmTeam()
        settle()

        assertThat(stateAs<Home>().home.teamName()).isEqualTo(selected)
        assertThat(repository.savedSeason().economy().isOpen).isTrue()
    }

    @Test
    fun endingTheSeasonWithExpiringContractsWarnsAndCancellingStaysAtHome() {
        val home = openHome(finishedSeasonWithEconomy())
        val expiringName = nameOfAnExpiringPlayer()

        model.openSeasonSummary()
        settle()
        val warned = stateAs<Home>()
        model.cancelSeasonEnd()
        settle()

        assertThat(warned.seasonEndWarning).contains(expiringName)
        assertThat(state()).isEqualTo(home)
    }

    @Test
    fun aRenewalSignedAfterTheLastRoundKeepsThePlayerInTheNewSeason() {
        openHome(finishedSeasonWithEconomy())
        model.openSeasonSummary()
        model.cancelSeasonEnd()
        settle()
        val index = indexOfAPlayerWith(expiringContract = true)
        val name = openSheetOf(index).player.name()

        signAtTheRequestOfTheOpenSheet()
        model.back()
        model.back()
        model.openSeasonSummary()
        settle()
        model.confirmSeasonEnd()
        model.startNewSeason()
        settle()

        val next = repository.savedSeason()
        val roster = next.league().teamNamed(userTeamOfTheBundledLeague()).squad().players()
        assertThat(roster.map { player -> player.name() }).contains(name)
    }

    @Test
    fun theOwnPlayerSheetOpenedFromTheSeasonSummaryCannotRenew() {
        openHome(finishedSeasonWithEconomy())
        val index = indexOfAPlayerWith(expiringContract = true)
        model.openSeasonSummary()
        model.confirmSeasonEnd()

        model.openTeamDetail(userTeamOfTheBundledLeague())
        model.openPlayer(index)
        settle()

        val sheet = stateAs<PlayerSheet>()
        assertThat(sheet.rosterIndex).isNull()
        assertThat(sheet.player.negotiation()).isEqualTo(NegotiationView.none())
    }

    @Test
    fun theSeasonAfterTheEndOfTheSeasonCarriesTheEconomy() {
        openHome(finishedSeasonWithEconomy())

        model.openSeasonSummary()
        model.confirmSeasonEnd()
        settle()
        stateAs<SeasonSummary>()
        model.startNewSeason()
        settle()
        model.continueAfterSeasonStart()
        settle()

        val next = repository.savedSeason()
        assertThat(stateAs<Home>().home.teamName()).isEqualTo(userTeamOfTheBundledLeague())
        assertThat(next.economy().isOpen).isTrue()
        assertThat(next.seasonNumber()).isEqualTo(2)
    }

    @Test
    fun theCommandsGoThroughTheSingleExecutorInTheOrderTheyArrive() {
        openHome(seasonWithEconomyInProgress())
        val index = indexOfAPlayerWith(expiringContract = true)
        val negotiation = openSheetOf(index).player.negotiation()
        val years = negotiation.selectedYears()
        val request = requestOf(negotiation)
        val expectedAnswer = answerOfSigningTwiceOnACopyOfTheSavedSeason(index, years, request)

        model.offerRenewal(years, request)
        model.offerRenewal(years, request)
        settle()

        assertThat(stateAs<PlayerSheet>().renewalResponse).isEqualTo(expectedAnswer)
        assertThat(repository.saveAttemptCount).isEqualTo(2)
        assertThat(repository.threadsThatSaved.map { thread -> thread.name }).containsOnly(WORKER_NAME)
    }

    @Test
    fun theSheetOpenedFromTheLineupRenewsTheContractOfThatPlayerOnly() {
        openHome(seasonWithEconomyInProgress())
        val index = indexOfAnExpiringPlayerAfterTheFirst()
        val expectedName = presenter.playerDetail(repository.savedSeason(), index).name()
        model.openNextMatch()
        model.openLineup()
        settle()

        model.openLineupPlayer(index)
        settle()
        val sheet = stateAs<PlayerSheet>()
        signAtTheRequestOfTheOpenSheet()
        settle()

        assertThat(sheet.rosterIndex).isEqualTo(index)
        assertThat(sheet.player.name()).isEqualTo(expectedName)
        assertThat(namesWithAnAgreedRenewal(repository.savedSeason())).containsExactly(expectedName)
    }

    @Test
    fun theSheetOpenedFromTheRatingsRenewsTheContractOfThatPlayerOnly() {
        openHome(seasonWithEconomyInProgress())
        val index = indexOfAnExpiringPlayerAfterTheFirst()
        val expectedName = presenter.playerDetail(repository.savedSeason(), index).name()
        openRatingsRatedWith(expectedName)

        model.openRatedPlayer(userTeamOfTheBundledLeague(), expectedName)
        settle()
        val sheet = stateAs<PlayerSheet>()
        signAtTheRequestOfTheOpenSheet()
        settle()

        assertThat(sheet.rosterIndex).isEqualTo(index)
        assertThat(sheet.player.name()).isEqualTo(expectedName)
        assertThat(namesWithAnAgreedRenewal(repository.savedSeason())).containsExactly(expectedName)
    }

    private fun nameOfAnExpiringPlayer(): String {
        val index = indexOfAPlayerWith(expiringContract = true)
        return presenter.playerDetail(repository.savedSeason(), index).name()
    }

    private fun openRatingsRatedWith(playerName: String) {
        model.openNextMatch()
        model.play()
        settle()
        val playing = stateAs<Playing>()
        val ratings = ratingsOfTheUserPlayer(playing, playerName)
        model.finishMatch(playing.matchKey, summaryOf(Score(1, 0)).withRatings(ratings))
        settle()
        model.showRatings()
        settle()
        stateAs<MatchRatingsSheet>()
    }

    private fun ratingsOfTheUserPlayer(playing: Playing, playerName: String): MatchRatings {
        val userTeam = userTeamOfTheBundledLeague()
        val rating = PlayerRating(userTeam, playerName, Role.MIDFIELDER, FULL_MATCH_MINUTES, RATING_TENTHS)
        if (playing.match.home().name() == userTeam) {
            return MatchRatings(listOf(rating), emptyList())
        }
        return MatchRatings(emptyList(), listOf(rating))
    }

    private fun indexOfAnExpiringPlayerAfterTheFirst(): Int {
        val squad = presenter.squad(repository.savedSeason())
        val players = squad.groups().flatMap { group -> group.players() }
        val index = players.last { player -> isRosterPlayerWith(player, true) }.index()
        assertThat(index).isGreaterThan(0)
        return index
    }

    private fun namesWithAnAgreedRenewal(season: Season): List<String> {
        val players = presenter.squad(season).groups().flatMap { group -> group.players() }
        return players
            .filter { player -> !player.youth() }
            .map { player -> presenter.playerDetail(season, player.index()).name() }
            .filter { name -> agreedRenewalOf(season, name) }
    }

    private fun openSheetOf(index: Int): PlayerSheet {
        model.openSquad()
        model.openPlayer(index)
        settle()
        return stateAs()
    }

    private fun indexOfAPlayerWith(expiringContract: Boolean): Int {
        val squad = presenter.squad(repository.savedSeason())
        val players = squad.groups().flatMap { group -> group.players() }
        return players.first { player -> isRosterPlayerWith(player, expiringContract) }.index()
    }

    private fun isRosterPlayerWith(player: SquadPlayerView, expiringContract: Boolean): Boolean {
        val marked = player.contractMark().isNotBlank()
        return !player.youth() && marked == expiringContract
    }

    private fun signAtTheRequestOfTheOpenSheet() {
        val negotiation = stateAs<PlayerSheet>().player.negotiation()
        model.offerRenewal(negotiation.selectedYears(), requestOf(negotiation))
    }

    private fun requestOf(negotiation: NegotiationView): Int = negotiation.offerOptions().first().amountThousands()

    private fun answerOfSigningOnACopyOfTheSavedSeason(index: Int): String {
        val copy = repository.savedSeason()
        val negotiation = presenter.playerDetail(copy, index).negotiation()
        return offerAtTheRequest(copy, index, negotiation).text()
    }

    private fun answerOfSigningTwiceOnACopyOfTheSavedSeason(index: Int, years: Int, request: Int): String {
        val copy = repository.savedSeason()
        presenter.offerRenewal(copy, index, years, request)
        return presenter.offerRenewal(copy, index, years, request).text()
    }

    private fun offerAtTheRequest(season: Season, index: Int, negotiation: NegotiationView): RenewalResponseView =
        presenter.offerRenewal(season, index, negotiation.selectedYears(), requestOf(negotiation))

    private fun agreedRenewalOf(season: Season, playerName: String): Boolean {
        val id = season.league().idOf(userTeamOfTheBundledLeague(), playerName)
        val contract = season.economy().contracts().contractOf(id).orElseThrow()
        return contract.hasRenewal()
    }

    private fun rivalTeamName(): String {
        val user = userTeamOfTheBundledLeague()
        val teams = repository.savedSeason().league().groups().flatMap { group -> group.teamNames() }
        return teams.first { name -> name != user }
    }

    private fun firstRosterIndexOfTheOpenSquad(): Int {
        val open = stateAs<LeagueScreenState.TeamSheet>()
        val players = open.squad.groups().flatMap { group -> group.players() }
        return players.first { player -> !player.youth() }.index()
    }

    private fun openHome(saved: Season): Home {
        repository = InMemorySeasonRepository(saved)
        model = newModel(quietPastProgression())
        model.continueSaved()
        settle()
        return stateAs()
    }

    private fun newModel(progression: SeasonProgression): LeagueViewModel {
        val newLeagues = NewLeagueFactory(LeagueFactory.standard()) { SEED }
        val planner = UserMatchPlanner.standard()
        return LeagueViewModel(repository, newLeagues, progression, presenter, planner, worker)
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
