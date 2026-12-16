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
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.Standings
import org.tasktelemetry.matchsimulator.league.generation.LeagueFactory
import org.tasktelemetry.matchsimulator.league.model.PlayerId
import org.tasktelemetry.matchsimulator.league.model.Season
import org.tasktelemetry.matchsimulator.league.presentation.LeaguePresenter
import org.tasktelemetry.matchsimulator.league.presentation.MarketFilterView
import org.tasktelemetry.matchsimulator.league.simulation.UserMatchPlanner

private const val SETTLE_SECONDS = 20L
private const val WORKER_NAME = "market-test-worker"
private const val SEED = 12345L
private const val ALL_LABEL = 0
private const val NOT_A_LABEL = 99
private const val NOT_A_PLAYER = Int.MAX_VALUE

@Timeout(120)
class MarketViewModelTest {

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
    fun fromTheHomeTheCommandOpensTheMarketWithTheViewOfThePresenterAndBackReturnsToTheHome() {
        val home = openHome(seasonWithOpenMarket())
        val saved = repository.savedSeason()

        model.openMarket()
        settle()
        val market = stateAs<Market>()
        model.back()
        settle()

        assertThat(market.view).isEqualTo(presenter.market(saved, MarketFilterView.all()))
        assertThat(state()).isEqualTo(home)
    }

    @Test
    fun fromAnotherScreenTheCommandIsIgnored() {
        openHome(seasonWithOpenMarket())
        model.openStandings()
        settle()
        val standings = stateAs<Standings>()

        model.openMarket()
        settle()

        assertThat(state()).isSameAs(standings)
    }

    @Test
    fun withoutTheMarketTheCommandIsIgnored() {
        val home = openHome(seasonWithEconomyInProgress())

        model.openMarket()
        settle()

        assertThat(state()).isEqualTo(home)
    }

    @Test
    fun filteringReadsTheViewAgainWithoutChangingNorSavingTheSeason() {
        openHome(seasonWithOpenMarket())
        val saved = repository.savedSeason()
        val fileBefore = repository.savedFileContent()
        model.openMarket()
        settle()
        val roleLabelIndex = roleLabelIndexOfTheFirstLine()

        model.filterMarket(ALL_LABEL, roleLabelIndex)
        settle()
        val filtered = stateAs<Market>()

        val roleLabel = filtered.view.roleLabels()[roleLabelIndex]
        assertThat(filtered.view).isEqualTo(presenter.market(saved, filtered.view.filter()))
        assertThat(filtered.view.lines()).isNotEmpty()
        assertThat(filtered.view.lines()).allMatch { line -> line.roleLabel() == roleLabel }
        assertThat(repository.saveAttemptCount).isZero()
        assertThat(repository.savedFileContent()).isEqualTo(fileBefore)
    }

    @Test
    fun aFilterThatTheViewDoesNotOfferIsIgnored() {
        openHome(seasonWithOpenMarket())
        model.openMarket()
        settle()
        val market = stateAs<Market>()

        model.filterMarket(NOT_A_LABEL, ALL_LABEL)
        model.filterMarket(ALL_LABEL, NOT_A_LABEL)
        settle()

        assertThat(state()).isSameAs(market)
    }

    @Test
    fun touchingAPlayerOpensTheSheetAndBackReturnsToTheListWithTheFilter() {
        openHome(seasonWithOpenMarket())
        val saved = repository.savedSeason()
        model.openMarket()
        settle()
        val roleLabelIndex = roleLabelIndexOfTheFirstLine()
        model.filterMarket(ALL_LABEL, roleLabelIndex)
        settle()
        val market = stateAs<Market>()
        val playerId = market.view.lines().first().playerId()

        model.openMarketPlayer(playerId)
        settle()
        val sheet = stateAs<MarketPlayerSheet>()
        model.back()
        settle()

        assertThat(sheet.player).isEqualTo(presenter.marketPlayerDetail(saved, PlayerId.of(playerId)))
        assertThat(sheet.filter).isEqualTo(market.view.filter())
        assertThat(state()).isEqualTo(market)
    }

    @Test
    fun aPlayerThatTheListDoesNotOfferIsIgnored() {
        openHome(seasonWithOpenMarket())
        model.openMarket()
        settle()
        val market = stateAs<Market>()

        model.openMarketPlayer(NOT_A_PLAYER)
        settle()

        assertThat(state()).isSameAs(market)
    }

    @Test
    fun theCommandsGoThroughTheSingleExecutorInTheOrderTheyArrive() {
        openHome(seasonWithOpenMarket())

        model.openMarket()
        model.back()
        model.openMarket()
        model.back()
        settle()

        assertThat(state()).isInstanceOf(Home::class.java)
    }

    private fun roleLabelIndexOfTheFirstLine(): Int {
        val view = stateAs<Market>().view
        val firstRoleLabel = view.lines().first().roleLabel()
        return view.roleLabels().indexOf(firstRoleLabel)
    }

    private fun openHome(saved: Season): Home {
        repository = InMemorySeasonRepository(saved)
        val newLeagues = NewLeagueFactory(LeagueFactory.standard()) { SEED }
        val planner = UserMatchPlanner.standard()
        val progression = SeasonProgression.standard()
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
