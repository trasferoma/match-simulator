package org.tasktelemetry.matchsimulator.android.league

import org.tasktelemetry.matchsimulator.engine.knockout.KnockoutResult
import org.tasktelemetry.matchsimulator.league.cup.CupTieReader
import org.tasktelemetry.matchsimulator.league.economy.clubsize.ClubSizeLogFormatter
import org.tasktelemetry.matchsimulator.league.evolution.SeasonEvolution
import org.tasktelemetry.matchsimulator.league.model.ExternalMatchResult
import org.tasktelemetry.matchsimulator.league.model.League
import org.tasktelemetry.matchsimulator.league.model.Season
import org.tasktelemetry.matchsimulator.league.past.PastProgressListener
import org.tasktelemetry.matchsimulator.league.simulation.LeagueSimulator
import org.tasktelemetry.matchsimulator.league.simulation.UserMatch
import org.tasktelemetry.matchsimulator.league.transition.CareerStarter
import org.tasktelemetry.matchsimulator.league.transition.NextSeasonStarter

class SeasonProgression(
    val closeRound: (Season, ExternalMatchResult) -> Unit,
    val closeCupTurn: (Season, UserMatch, KnockoutResult) -> Unit,
    val startNextSeason: (Season) -> Season,
    val playPast: (League, PastProgressListener) -> Season,
    val evolveNextSeason: (Season) -> SeasonEvolution = { finished -> SeasonEvolution(startNextSeason(finished)) },
    val startCareer: (Season, String) -> Unit = CareerStarter.standard()::start,
    val settleWaitingCupTurn: (Season) -> Unit = {},
) {

    companion object {

        fun standard(
            playPast: (League, PastProgressListener) -> Season,
            clubSizeLog: ClubSizeLog = ClubSizeLog.none(),
            simulator: LeagueSimulator = LeagueSimulator.standard(),
        ): SeasonProgression {
            val cupTies = CupTieReader.standard()
            val starter = NextSeasonStarter.standard()
            val careerStarter = CareerStarter.standard()
            val closeCupTurn = cupTurnClosing(simulator, cupTies)
            val evolveAndLog = evolutionLogging(starter, clubSizeLog)
            return SeasonProgression(
                simulator::playRound,
                closeCupTurn,
                starter::startNextSeason,
                playPast,
                evolveAndLog,
                careerStarter::start,
                simulator::simulateWaitingCupTurnWithoutTheUser,
            )
        }

        private fun evolutionLogging(
            starter: NextSeasonStarter,
            clubSizeLog: ClubSizeLog,
        ): (Season) -> SeasonEvolution {
            val formatter = ClubSizeLogFormatter.standard()
            return { finished ->
                val evolution = starter.startNextSeasonWithEvolution(finished)
                val rows = formatter.rowsOf(finished, evolution.clubSizeReview())
                clubSizeLog.record(rows)
                evolution
            }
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
