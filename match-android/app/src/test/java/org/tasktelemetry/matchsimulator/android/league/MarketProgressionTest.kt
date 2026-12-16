package org.tasktelemetry.matchsimulator.android.league

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import org.tasktelemetry.matchsimulator.android.NaturalLineups
import org.tasktelemetry.matchsimulator.engine.MatchSide
import org.tasktelemetry.matchsimulator.engine.state.Score
import org.tasktelemetry.matchsimulator.league.generation.LeagueFactory
import org.tasktelemetry.matchsimulator.league.model.PlayerId
import org.tasktelemetry.matchsimulator.league.model.Season
import org.tasktelemetry.matchsimulator.league.presentation.LeaguePresenter
import org.tasktelemetry.matchsimulator.league.presentation.RoundAvailabilityView
import org.tasktelemetry.matchsimulator.league.simulation.MatchCompetition
import org.tasktelemetry.matchsimulator.league.simulation.UserMatchPlanner

private const val SALE_PERCENT = 60
private const val ROUNDS_FOR_THE_SALE = 20

private val appProgression: SeasonProgression by lazy { SeasonProgression.standard() }
private val userMatches: UserMatchPlanner by lazy { UserMatchPlanner.standard() }
private val presenter: LeaguePresenter by lazy { LeaguePresenter.italian() }

private data class SeasonRun(val season: Season, val computerClubsBought: Boolean)

private val finishedRun: SeasonRun by lazy { playTheWholeSeason() }

private fun firstSeasonOfTheApp(): Season {
    val league = LeagueFactory.standard().bundled()
    val leagueWithUser = league.withUserTeam(userTeamOfTheBundledLeague())
    return appProgression.startFirstSeason(leagueWithUser)
}

private fun playTheWholeSeason(): SeasonRun {
    val season = firstSeasonOfTheApp()
    var computerClubsBought = false
    while (!season.isOver()) {
        val closedLeagueRound = playTheUserMatch(season)
        if (closedLeagueRound) {
            computerClubsBought = computerClubsBought || computerClubsBoughtInTheLastClosing(season)
        }
    }
    return SeasonRun(season, computerClubsBought)
}

private fun computerClubsBoughtInTheLastClosing(season: Season): Boolean {
    val userTeam = season.league().userTeamName()
    val transfers = season.market().lastTransfers()
    return transfers.any { transfer -> transfer.buyerTeam() != userTeam }
}

private fun playTheUserMatch(season: Season): Boolean {
    rememberTheNaturalLineup(season)
    val match = userMatches.nextUserMatch(season).orElseThrow()
    if (match.competition() == MatchCompetition.CUP) {
        val knockout = knockoutSummaryWonBy(MatchSide.HOME).knockoutResult().orElseThrow()
        appProgression.closeCupTurn(season, match, knockout)
        return false
    }
    val userResult = match.resultWith(summaryOf(Score(0, 0)))
    appProgression.closeRound(season, userResult)
    return true
}

private fun rememberTheNaturalLineup(season: Season) {
    val league = season.league()
    val squad = league.teamNamed(league.userTeamName()).squad()
    val draft = NaturalLineups.draftFor(squad)
    season.confirmUserLineup(draft, emptyList())
}

@Timeout(300)
class MarketProgressionTest {

    @Test
    fun withTheAppConstructionTheComputerClubsBuyAndAfterTheLastRoundNothingMoves() {
        val run = finishedRun

        assertThat(run.computerClubsBought).isTrue()
        assertThat(run.season.market().isOpen).isTrue()
        assertThat(run.season.market().lastTransfers()).isEmpty()
    }

    @Test
    fun aPlayerOfTheUserListedAtSixtyPercentIsBoughtAndTheRoundReportsTheSale() {
        val season = firstSeasonOfTheApp()
        val index = indexOfAPlayerThatCanBeListed(season)
        val league = season.league()
        val playerId = league.teamNamed(league.userTeamName()).playerIds()[index]
        val playerName = presenter.playerDetail(season, index).name()
        presenter.listPlayer(season, index, SALE_PERCENT)

        val availability = closeRoundsUntilTheUserLoses(season, playerId)

        val stillListed = season.market().listingOf(playerId).isPresent
        assertThat(availability)
            .describedAs("%s listed at %d%%, listing still open: %s", playerName, SALE_PERCENT, stillListed)
            .isNotNull()
        assertThat(availability!!.saleLines()).isNotEmpty()
        assertThat(availability.saleLines()).anyMatch { line -> line.contains(playerName) }
    }

    @Test
    fun theNewSeasonStartsFromAnUpdatedMarket() {
        val finished = finishedRun.season

        val evolved = appProgression.evolveNextSeason(finished)

        val next = evolved.season()
        val idsBefore = freeAgentIdsOf(finished)
        val idsAfter = freeAgentIdsOf(next)
        assertThat(next.market().isOpen).isTrue()
        assertThat(idsAfter - idsBefore).isNotEmpty()
    }

    private fun freeAgentIdsOf(season: Season): Set<PlayerId> =
        season.market().freeAgents().map { freeAgent -> freeAgent.id() }.toSet()

    private fun indexOfAPlayerThatCanBeListed(season: Season): Int =
        presenter.squad(season).groups()
            .flatMap { group -> group.players() }
            .filter { player -> !player.youth() }
            .filter { player -> presenter.playerDetail(season, player.index()).sale().saleOffered() }
            .maxBy { player -> player.stars() }
            .index()

    private fun closeRoundsUntilTheUserLoses(season: Season, playerId: PlayerId): RoundAvailabilityView? {
        repeat(ROUNDS_FOR_THE_SALE) {
            val absencesBeforeTheRound = season.absences()
            playTheUserMatch(season)
            if (!isStillInTheUserRoster(season, playerId)) {
                return presenter.availabilityAfterRoundOf(absencesBeforeTheRound, season).orElse(null)
            }
        }
        return null
    }

    private fun isStillInTheUserRoster(season: Season, playerId: PlayerId): Boolean {
        val league = season.league()
        return league.teamNameOf(playerId).filter { team -> team == league.userTeamName() }.isPresent
    }
}
