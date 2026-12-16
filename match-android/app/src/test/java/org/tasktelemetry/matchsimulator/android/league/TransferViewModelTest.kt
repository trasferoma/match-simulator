package org.tasktelemetry.matchsimulator.android.league

import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.asCoroutineDispatcher
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.Home
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.Market
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.MarketPlayerSheet
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.PlayerSheet
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.TeamSheet
import org.tasktelemetry.matchsimulator.league.generation.LeagueFactory
import org.tasktelemetry.matchsimulator.league.model.PlayerId
import org.tasktelemetry.matchsimulator.league.model.Season
import org.tasktelemetry.matchsimulator.league.presentation.LeaguePresenter
import org.tasktelemetry.matchsimulator.league.simulation.UserMatchPlanner

private const val SETTLE_SECONDS = 20L
private const val WORKER_NAME = "transfer-test-worker"
private const val SEED = 12345L
private const val SALE_PERCENT = 60
private const val NO_MONEY = 0

@Timeout(120)
class TransferViewModelTest {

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
    fun aPurchaseIsSavedAndReopensTheSheetWithTheResponseAndTheListNoLongerOffersThePlayer() {
        openHome(seasonWithOpenMarket())
        val playerId = openTheSheetOfTheFirstMarketPlayer()

        model.buyPlayer()
        settle()
        val sheet = stateAs<MarketPlayerSheet>()
        model.back()
        settle()

        val saved = repository.savedSeason()
        val userTeam = saved.league().userTeamName()
        assertThat(repository.savedCount).isEqualTo(1)
        assertThat(saved.league().teamNameOf(PlayerId.of(playerId))).contains(userTeam)
        assertThat(sheet.response).isNotBlank()
        assertThat(sheet.player).isEqualTo(presenter.marketPlayerDetail(saved, PlayerId.of(playerId)))
        val offeredIds = stateAs<Market>().view.lines().map { line -> line.playerId() }
        assertThat(offeredIds).doesNotContain(playerId)
    }

    @Test
    fun aRefusedPurchaseShowsTheReasonAndLeavesTheSavedFileUntouched() {
        openHome(seasonWithOpenMarket(NO_MONEY))
        val playerId = openTheSheetOfTheFirstMarketPlayer()
        val fileBefore = repository.savedFileContent()

        model.buyPlayer()
        settle()
        val sheet = stateAs<MarketPlayerSheet>()

        val saved = repository.savedSeason()
        val userTeam = saved.league().userTeamName()
        assertThat(sheet.response).isNotBlank()
        assertThat(sheet.response).isEqualTo(sheet.player.transfer().refusalLine())
        assertThat(sheet.player.transfer().purchaseOffered()).isFalse()
        assertThat(saved.league().teamNameOf(PlayerId.of(playerId)).filter { team -> team == userTeam }).isEmpty()
        assertThat(repository.savedFileContent()).isEqualTo(fileBefore)
    }

    @Test
    fun listingFromTheSheetSavesTheListingAndTheSquadShowsTheSaleMarkOnReturn() {
        openHome(seasonWithOpenMarket())
        val index = openTheSheetOfAPlayerThatCanBeListed()

        model.listPlayer(SALE_PERCENT)
        settle()
        val sheet = stateAs<PlayerSheet>()
        model.back()
        settle()

        val saved = repository.savedSeason()
        val userTeam = saved.league().userTeamName()
        val userListings = saved.market().listings().filter { listing -> listing.sellerTeam() == userTeam }
        val markedIndexes = stateAs<TeamSheet>().squad.groups()
            .flatMap { group -> group.players() }
            .filter { player -> player.saleMark().isNotBlank() }
            .map { player -> player.index() }
        assertThat(sheet.player.sale().listed()).isTrue()
        assertThat(sheet.renewalResponse).isNotBlank()
        assertThat(userListings).hasSize(1)
        assertThat(userListings.single().percent()).isEqualTo(SALE_PERCENT)
        assertThat(markedIndexes).containsExactly(index)
    }

    @Test
    fun withdrawingFromTheSheetSavesTheWithdrawalAndOffersTheSaleAgain() {
        openHome(seasonWithOpenMarket())
        openTheSheetOfAPlayerThatCanBeListed()
        model.listPlayer(SALE_PERCENT)
        settle()

        model.withdrawPlayer()
        settle()
        val sheet = stateAs<PlayerSheet>()

        val saved = repository.savedSeason()
        val userTeam = saved.league().userTeamName()
        val userListings = saved.market().listings().filter { listing -> listing.sellerTeam() == userTeam }
        assertThat(sheet.player.sale().listed()).isFalse()
        assertThat(sheet.player.sale().saleOffered()).isTrue()
        assertThat(userListings).isEmpty()
        assertThat(repository.savedCount).isEqualTo(2)
    }

    @Test
    fun aListingSurvivesAForcedClosureAndComesBackFromTheSavedFile() {
        openHome(seasonWithOpenMarket())
        openTheSheetOfAPlayerThatCanBeListed()
        model.listPlayer(SALE_PERCENT)
        settle()
        val saved = repository.savedSeason()
        val userTeam = saved.league().userTeamName()
        val listedId = saved.market().listings().single { listing -> listing.sellerTeam() == userTeam }.id()

        startAgainFromTheSavedFile()
        model.openMarket()
        settle()

        val marked = stateAs<Market>().view.lines().filter { line -> line.saleMark().isNotBlank() }
        assertThat(marked.map { line -> line.playerId() }).containsExactly(listedId.value())
    }

    @Test
    fun theCommandsRunOnTheWorkerInTheOrderTheyArrive() {
        openHome(seasonWithOpenMarket())
        openTheSheetOfTheFirstMarketPlayer()

        model.buyPlayer()
        model.back()
        settle()

        assertThat(state()).isInstanceOf(Market::class.java)
        assertThat(repository.threadsThatSaved).isNotEmpty()
        assertThat(repository.threadsThatSaved).allMatch { thread -> thread.name == WORKER_NAME }
    }

    private fun openTheSheetOfTheFirstMarketPlayer(): Int {
        model.openMarket()
        settle()
        val playerId = stateAs<Market>().view.lines().first().playerId()
        model.openMarketPlayer(playerId)
        settle()
        stateAs<MarketPlayerSheet>()
        return playerId
    }

    private fun openTheSheetOfAPlayerThatCanBeListed(): Int {
        val saved = repository.savedSeason()
        val squad = presenter.squad(saved)
        val index = squad.groups()
            .flatMap { group -> group.players() }
            .filter { player -> !player.youth() }
            .first { player -> presenter.playerDetail(saved, player.index()).sale().saleOffered() }
            .index()
        model.openSquad()
        settle()
        stateAs<TeamSheet>()
        model.openPlayer(index)
        settle()
        stateAs<PlayerSheet>()
        return index
    }

    private fun openHome(saved: Season): Home {
        repository = InMemorySeasonRepository(saved)
        model = newModel()
        model.continueSaved()
        settle()
        return stateAs()
    }

    private fun startAgainFromTheSavedFile() {
        model = newModel()
        model.continueSaved()
        settle()
        stateAs<Home>()
    }

    private fun newModel(): LeagueViewModel {
        val newLeagues = NewLeagueFactory(LeagueFactory.standard()) { SEED }
        val planner = UserMatchPlanner.standard()
        val progression = SeasonProgression.standard()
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
