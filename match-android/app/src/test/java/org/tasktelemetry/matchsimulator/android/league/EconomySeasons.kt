package org.tasktelemetry.matchsimulator.android.league

import org.tasktelemetry.matchsimulator.android.NaturalLineups
import org.tasktelemetry.matchsimulator.league.generation.LeagueFactory
import org.tasktelemetry.matchsimulator.league.model.League
import org.tasktelemetry.matchsimulator.league.model.Season
import org.tasktelemetry.matchsimulator.league.presentation.LeaguePresenter
import org.tasktelemetry.matchsimulator.league.simulation.LeagueSimulator
import org.tasktelemetry.matchsimulator.league.transition.FirstSeasonStarter

private val bundledLeague: League by lazy { LeagueFactory.standard().bundled() }

internal fun userTeamOfTheBundledLeague(): String = bundledLeague.groups().first().teamNames().first()

internal fun seasonWithEconomyInProgress(): Season {
    val user = userTeamOfTheBundledLeague()
    val leagueWithUser = bundledLeague.withUserTeam(user)
    val season = FirstSeasonStarter.standardWithoutMarket().start(leagueWithUser)
    val lineup = NaturalLineups.draftFor(bundledLeague.teamNamed(user).squad())
    season.confirmUserLineup(lineup, emptyList())
    return season
}

internal fun finishedSeasonWithEconomy(): Season {
    val leagueWithUser = bundledLeague.withUserTeam(userTeamOfTheBundledLeague())
    val season = FirstSeasonStarter.standardWithoutMarket().start(leagueWithUser)
    LeagueSimulator.standard().simulateSeason(season)
    return season
}

internal fun seasonWithoutEconomy(): Season {
    val leagueWithUser = bundledLeague.withUserTeam(userTeamOfTheBundledLeague())
    return Season.started(leagueWithUser)
}

internal fun indexOfAnExpiringPlayerOf(season: Season): Int {
    val squad = LeaguePresenter.italian().squad(season)
    val players = squad.groups().flatMap { group -> group.players() }
    return players.first { player -> !player.youth() && player.contractMark().isNotBlank() }.index()
}

internal fun seasonWithTalksInProgress(): Season {
    val season = seasonWithEconomyInProgress()
    val presenter = LeaguePresenter.italian()
    val index = indexOfAnExpiringPlayerOf(season)
    val negotiation = presenter.playerDetail(season, index).negotiation()
    val lowestOffer = negotiation.offerOptions().last().amountThousands()
    presenter.offerRenewal(season, index, negotiation.selectedYears(), lowestOffer)
    return season
}
