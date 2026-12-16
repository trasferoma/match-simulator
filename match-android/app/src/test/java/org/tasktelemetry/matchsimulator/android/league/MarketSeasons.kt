package org.tasktelemetry.matchsimulator.android.league

import org.tasktelemetry.matchsimulator.league.economy.ClubAccount
import org.tasktelemetry.matchsimulator.league.generation.LeagueFactory
import org.tasktelemetry.matchsimulator.league.model.League
import org.tasktelemetry.matchsimulator.league.model.Season
import org.tasktelemetry.matchsimulator.league.transition.FirstSeasonStarter

private const val PLENTY_OF_MONEY_THOUSANDS = 1_000_000_000

private val leagueOfTheMarket: League by lazy { LeagueFactory.standard().bundled() }

internal fun seasonWithOpenMarket(userBalanceThousands: Int = PLENTY_OF_MONEY_THOUSANDS): Season {
    val user = userTeamOfTheBundledLeague()
    val leagueWithUser = leagueOfTheMarket.withUserTeam(user)
    val season = FirstSeasonStarter.standard().start(leagueWithUser)
    setBalanceOf(season, user, userBalanceThousands)
    return season
}

private fun setBalanceOf(season: Season, team: String, balanceThousands: Int) {
    val economy = season.economy()
    val opened = economy.account(team)
    val forced = ClubAccount(opened.size(), balanceThousands, emptyList())
    season.recordEconomy(economy.withAccount(team, forced))
}
