package org.tasktelemetry.matchsimulator.android.league

import org.tasktelemetry.matchsimulator.engine.knockout.KnockoutResult
import org.tasktelemetry.matchsimulator.league.cup.CupTieReader
import org.tasktelemetry.matchsimulator.league.evolution.SeasonEvolution
import org.tasktelemetry.matchsimulator.league.model.ExternalMatchResult
import org.tasktelemetry.matchsimulator.league.model.Season
import org.tasktelemetry.matchsimulator.league.simulation.InstantCupTurn
import org.tasktelemetry.matchsimulator.league.simulation.InstantRound
import org.tasktelemetry.matchsimulator.league.simulation.LeagueSimulator
import org.tasktelemetry.matchsimulator.league.simulation.UserMatch
import org.tasktelemetry.matchsimulator.league.transition.NextSeasonStarter

class SeasonProgression(
    val closeRound: (Season, ExternalMatchResult) -> Unit,
    val closeCupTurn: (Season, UserMatch, KnockoutResult) -> Unit,
    val startNextSeason: (Season) -> Season,
    val evolveNextSeason: (Season) -> SeasonEvolution = { finished -> SeasonEvolution(startNextSeason(finished)) },
    val playRoundInstantly: (Season) -> InstantRound = { error(NO_INSTANT_MATCHES) },
    val playCupTurnInstantly: (Season) -> InstantCupTurn = { error(NO_INSTANT_MATCHES) },
) {

    companion object {

        private const val NO_INSTANT_MATCHES = "this progression plays no match instantly"

        fun standard(): SeasonProgression {
            val simulator = LeagueSimulator.standard()
            val cupTies = CupTieReader.standard()
            val starter = NextSeasonStarter.standard()
            val closeCupTurn = cupTurnClosing(simulator, cupTies)
            return SeasonProgression(
                simulator::playRound,
                closeCupTurn,
                starter::startNextSeason,
                starter::startNextSeasonWithEvolution,
                simulator::playRoundInstantly,
                simulator::playCupTurnInstantly,
            )
        }

        private fun cupTurnClosing(
            simulator: LeagueSimulator,
            cupTies: CupTieReader,
        ): (Season, UserMatch, KnockoutResult) -> Unit = { season, match, result ->
            val tie = cupTies.from(match.home().name(), match.away().name(), result)
            simulator.playCupTurn(season, tie)
        }
    }
}
