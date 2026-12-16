package org.tasktelemetry.matchsimulator.android.league

import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.asCoroutineDispatcher
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.Home
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.PlayerSheet
import org.tasktelemetry.matchsimulator.league.generation.LeagueFactory
import org.tasktelemetry.matchsimulator.league.model.PlayerId
import org.tasktelemetry.matchsimulator.league.model.Season
import org.tasktelemetry.matchsimulator.league.presentation.LeaguePresenter
import org.tasktelemetry.matchsimulator.league.presentation.NegotiationView
import org.tasktelemetry.matchsimulator.league.presentation.RenewalResponseView
import org.tasktelemetry.matchsimulator.league.simulation.LeagueSimulator
import org.tasktelemetry.matchsimulator.league.simulation.UserMatchPlanner

private const val SETTLE_SECONDS = 20L
private const val WORKER_NAME = "talks-test-worker"
private const val SEED = 12345L
private const val ANY_AMOUNT_THOUSANDS = 1000
private const val FOURTH_OFFER = 3
private const val MOST_OFFERS_BEFORE_THE_BREAK = 6
private const val ROUNDS_BEFORE_REOPENING = 4

@Timeout(120)
class TalksViewModelTest {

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
    fun choosingTheTermChangesTheRequestShownWithoutChangingNorSavingTheSeason() {
        openHome(seasonWithEconomyInProgress())
        val index = indexOfAnExpiringPlayerOf(repository.savedSeason())
        val sheetBefore = openSheetOf(index)
        val fileBefore = repository.savedFileContent()
        val otherYears = anotherTermThan(sheetBefore.player.negotiation())
        val expected = presenter.playerDetail(repository.savedSeason(), index, otherYears)

        model.selectTerm(otherYears)
        settle()
        val sheetAfter = stateAs<PlayerSheet>()

        assertThat(sheetAfter.player).isEqualTo(expected)
        assertThat(sheetAfter.years).isEqualTo(otherYears)
        assertThat(sheetAfter.player.negotiation().selectedYears()).isEqualTo(otherYears)
        assertThat(sheetAfter.player.negotiation().requestLine())
            .isNotEqualTo(sheetBefore.player.negotiation().requestLine())
        assertThat(sheetAfter.rosterIndex).isEqualTo(index)
        assertThat(sheetAfter.returnTo).isEqualTo(sheetBefore.returnTo)
        assertThat(repository.saveAttemptCount).isZero()
        assertThat(repository.savedFileContent()).isEqualTo(fileBefore)
    }

    @Test
    fun anOfferBelowTheRequestLowersTheRequestSavesAndReopensTheSheetWithTheAnswer() {
        openHome(seasonWithEconomyInProgress())
        val index = indexOfAnExpiringPlayerOf(repository.savedSeason())
        val sheetBefore = openSheetOf(index)
        val expected = answerOfOfferingBelowTheRequestOnACopy(index)

        offerBelowTheRequestOfTheOpenSheet()
        settle()
        val sheetAfter = stateAs<PlayerSheet>()

        val requestBefore = requestOf(sheetBefore.player.negotiation())
        val requestAfter = requestOf(sheetAfter.player.negotiation())
        assertThat(sheetAfter.renewalResponse).isEqualTo(expected.text())
        assertThat(sheetAfter.player).isEqualTo(expected.player())
        assertThat(requestAfter).isLessThan(requestBefore)
        assertThat(sheetAfter.years).isEqualTo(sheetBefore.player.negotiation().selectedYears())
        assertThat(sheetAfter.returnTo).isEqualTo(sheetBefore.returnTo)
        assertThat(sheetAfter.rosterIndex).isEqualTo(index)
        assertThat(repository.saveAttemptCount).isEqualTo(1)
        assertThat(talksOf(repository.savedSeason(), index)).isTrue()
        assertThat(agreedRenewalOf(repository.savedSeason(), index)).isFalse()
    }

    @Test
    fun anOfferAtTheLoweredRequestSignsAndTheSheetShowsTheRenewal() {
        openHome(seasonWithEconomyInProgress())
        val index = indexOfAnExpiringPlayerOf(repository.savedSeason())
        val sheetBefore = openSheetOf(index)
        offerBelowTheRequestOfTheOpenSheet()
        settle()

        acceptTheRequestOfTheOpenSheet()
        settle()
        val signed = stateAs<PlayerSheet>()

        assertThat(signed.player.negotiation()).isEqualTo(NegotiationView.none())
        assertThat(signed.player.contract().expiryLine()).isNotEqualTo(sheetBefore.player.contract().expiryLine())
        assertThat(signed.renewalResponse).isNotBlank()
        assertThat(repository.saveAttemptCount).isEqualTo(2)
        assertThat(agreedRenewalOf(repository.savedSeason(), index)).isTrue()
        assertThat(talksOf(repository.savedSeason(), index)).isFalse()
    }

    @Test
    fun repeatedLowOffersWearTheMoodDownAndBreakTheTalks() {
        openHome(seasonWithEconomyInProgress())
        val index = indexOfAnExpiringPlayerOf(repository.savedSeason())
        val moods = mutableListOf(openSheetOf(index).player.negotiation().moodLine())

        var offers = 0
        while (stateAs<PlayerSheet>().player.negotiation().offerEnabled() && offers < MOST_OFFERS_BEFORE_THE_BREAK) {
            offerTheLowestOfTheOpenSheet()
            settle()
            offers += 1
            moods.add(stateAs<PlayerSheet>().player.negotiation().moodLine())
        }
        val broken = stateAs<PlayerSheet>().player.negotiation()

        assertThat(moods.distinct().size).isGreaterThan(1)
        assertThat(broken.offerEnabled()).isFalse()
        assertThat(broken.offerOptions()).isEmpty()
        assertThat(broken.termOptions()).isEmpty()
        assertThat(broken.reopenLine()).isNotBlank()
        assertThat(broken.motiveLines()).isNotEmpty()
        assertThat(repository.saveAttemptCount).isEqualTo(offers)
        assertThat(talksOf(repository.savedSeason(), index)).isTrue()
    }

    @Test
    fun reopeningTheTalksOfBrokenTalksThatCanBeReopenedRestartsThemAndSaves() {
        val season = seasonWithBrokenTalksReopenableNow()
        openHome(season)
        val index = indexOfAnExpiringPlayerOf(repository.savedSeason())
        val sheetBefore = openSheetOf(index)
        val expected = presenter.reopenTalks(repository.savedSeason(), index)

        model.reopenTalks()
        settle()
        val sheetAfter = stateAs<PlayerSheet>()

        assertThat(sheetBefore.player.negotiation().reopenEnabled()).isTrue()
        assertThat(sheetAfter.renewalResponse).isEqualTo(expected.text())
        assertThat(sheetAfter.player).isEqualTo(expected.player())
        assertThat(sheetAfter.player.negotiation().offerEnabled()).isTrue()
        assertThat(sheetAfter.player.negotiation().reopenEnabled()).isFalse()
        assertThat(repository.saveAttemptCount).isEqualTo(1)
    }

    @Test
    fun reopeningTalksThatAreNotBrokenOrNotYetReopenableChangesNothingAndGetsTheAnswer() {
        openHome(seasonWithTalksInProgress())
        val index = indexOfAnExpiringPlayerOf(repository.savedSeason())
        val openSheet = openSheetOf(index)
        val expectedForOpen = presenter.reopenTalks(repository.savedSeason(), index).text()

        model.reopenTalks()
        settle()
        val afterOpen = stateAs<PlayerSheet>()

        assertThat(afterOpen.renewalResponse).isEqualTo(expectedForOpen)
        assertThat(afterOpen.player).isEqualTo(openSheet.player)

        openHome(seasonWithBrokenTalks())
        val brokenSheet = openSheetOf(index)
        val expectedForTooEarly = presenter.reopenTalks(repository.savedSeason(), index).text()

        model.reopenTalks()
        settle()
        val afterTooEarly = stateAs<PlayerSheet>()

        assertThat(brokenSheet.player.negotiation().reopenEnabled()).isFalse()
        assertThat(afterTooEarly.renewalResponse).isEqualTo(expectedForTooEarly)
        assertThat(afterTooEarly.player.negotiation()).isEqualTo(brokenSheet.player.negotiation())
        assertThat(agreedRenewalOf(repository.savedSeason(), index)).isFalse()
    }

    @Test
    fun theTalksCommandsAreIgnoredOutsideTheSheetOfAUserPlayer() {
        val home = openHome(seasonWithEconomyInProgress())

        sendAllTheTalksCommands()
        settle()

        assertThat(state()).isSameAs(home)

        model.openStandings()
        model.openTeamDetail(rivalTeamName())
        settle()
        model.openPlayer(firstRosterIndexOfTheOpenSquad())
        settle()
        val rivalSheet = stateAs<PlayerSheet>()

        sendAllTheTalksCommands()
        settle()

        assertThat(rivalSheet.rosterIndex).isNull()
        assertThat(state()).isSameAs(rivalSheet)
        assertThat(repository.saveAttemptCount).isZero()
    }

    @Test
    fun theCommandsGoThroughTheSingleExecutorInTheOrderTheyArrive() {
        openHome(seasonWithEconomyInProgress())
        val index = indexOfAnExpiringPlayerOf(repository.savedSeason())
        val negotiation = openSheetOf(index).player.negotiation()
        val years = negotiation.selectedYears()
        val amount = negotiation.offerOptions()[FOURTH_OFFER].amountThousands()
        val expectedAnswer = answerOfOfferingTwiceOnACopy(index, years, amount)

        model.offerRenewal(years, amount)
        model.offerRenewal(years, amount)
        settle()

        assertThat(stateAs<PlayerSheet>().renewalResponse).isEqualTo(expectedAnswer)
        assertThat(repository.saveAttemptCount).isEqualTo(2)
        assertThat(repository.threadsThatSaved.map { thread -> thread.name }).containsOnly(WORKER_NAME)
    }

    @Test
    fun aForcedClosureInTheMiddleOfTheTalksResumesFromTheSavedState() {
        openHome(seasonWithEconomyInProgress())
        val index = indexOfAnExpiringPlayerOf(repository.savedSeason())
        openSheetOf(index)
        offerBelowTheRequestOfTheOpenSheet()
        settle()
        val beforeTheClosure = stateAs<PlayerSheet>().player.negotiation()

        model = newModel()
        model.continueSaved()
        settle()
        val resumed = openSheetOf(index).player.negotiation()
        offerBelowTheRequestOfTheOpenSheet()
        settle()
        val afterTheResume = stateAs<PlayerSheet>().player.negotiation()

        assertThat(resumed).isEqualTo(beforeTheClosure)
        assertThat(requestOf(afterTheResume)).isLessThan(requestOf(resumed))
        assertThat(repository.saveAttemptCount).isEqualTo(2)
    }

    private fun sendAllTheTalksCommands() {
        model.selectTerm(1)
        model.offerRenewal(1, ANY_AMOUNT_THOUSANDS)
        model.reopenTalks()
    }

    private fun offerBelowTheRequestOfTheOpenSheet() {
        val negotiation = stateAs<PlayerSheet>().player.negotiation()
        val offer = negotiation.offerOptions()[FOURTH_OFFER]
        model.offerRenewal(negotiation.selectedYears(), offer.amountThousands())
    }

    private fun offerTheLowestOfTheOpenSheet() {
        val negotiation = stateAs<PlayerSheet>().player.negotiation()
        val offer = negotiation.offerOptions().last()
        model.offerRenewal(negotiation.selectedYears(), offer.amountThousands())
    }

    private fun acceptTheRequestOfTheOpenSheet() {
        val negotiation = stateAs<PlayerSheet>().player.negotiation()
        model.offerRenewal(negotiation.selectedYears(), requestOf(negotiation))
    }

    private fun requestOf(negotiation: NegotiationView): Int = negotiation.offerOptions().first().amountThousands()

    private fun anotherTermThan(negotiation: NegotiationView): Int =
        negotiation.termOptions().first { option -> !option.selected() }.years()

    private fun answerOfOfferingBelowTheRequestOnACopy(index: Int): RenewalResponseView {
        val copy = repository.savedSeason()
        val negotiation = presenter.playerDetail(copy, index).negotiation()
        val offer = negotiation.offerOptions()[FOURTH_OFFER]
        return presenter.offerRenewal(copy, index, negotiation.selectedYears(), offer.amountThousands())
    }

    private fun answerOfOfferingTwiceOnACopy(index: Int, years: Int, amount: Int): String {
        val copy = repository.savedSeason()
        presenter.offerRenewal(copy, index, years, amount)
        return presenter.offerRenewal(copy, index, years, amount).text()
    }

    private fun seasonWithBrokenTalks(): Season {
        val season = seasonWithEconomyInProgress()
        val index = indexOfAnExpiringPlayerOf(season)
        repeat(MOST_OFFERS_BEFORE_THE_BREAK) { offerTheLowestOn(season, index) }
        return season
    }

    private fun offerTheLowestOn(season: Season, index: Int) {
        val negotiation = presenter.playerDetail(season, index).negotiation()
        if (!negotiation.offerEnabled()) {
            return
        }
        val lowest = negotiation.offerOptions().last().amountThousands()
        presenter.offerRenewal(season, index, negotiation.selectedYears(), lowest)
    }

    private fun seasonWithBrokenTalksReopenableNow(): Season {
        val season = seasonWithBrokenTalks()
        repeat(ROUNDS_BEFORE_REOPENING) { LeagueSimulator.standard().simulateRound(season) }
        return season
    }

    private fun talksOf(season: Season, index: Int): Boolean {
        val id = idOf(season, index)
        return season.negotiations().talks().talksOf(id).isPresent
    }

    private fun agreedRenewalOf(season: Season, index: Int): Boolean {
        val id = idOf(season, index)
        val contract = season.economy().contracts().contractOf(id).orElseThrow()
        return contract.hasRenewal()
    }

    private fun idOf(season: Season, index: Int): PlayerId {
        val playerName = presenter.playerDetail(season, index).name()
        return season.league().idOf(userTeamOfTheBundledLeague(), playerName)
    }

    private fun openSheetOf(index: Int): PlayerSheet {
        model.openSquad()
        model.openPlayer(index)
        settle()
        return stateAs()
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
        model = newModel()
        model.continueSaved()
        settle()
        return stateAs()
    }

    private fun newModel(): LeagueViewModel {
        val newLeagues = NewLeagueFactory(LeagueFactory.standard()) { SEED }
        val planner = UserMatchPlanner.standard()
        return LeagueViewModel(repository, newLeagues, SeasonProgression.standard(), presenter, planner, worker)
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
