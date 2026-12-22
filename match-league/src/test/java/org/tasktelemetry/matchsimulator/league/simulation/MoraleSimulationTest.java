package org.tasktelemetry.matchsimulator.league.simulation;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.Season;

class MoraleSimulationTest {

    private final LeagueSimulator simulator = LeagueSimulator.standard();

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void aSimulatedRoundWithItsCupTurnUpdatesTheMoraleOfEveryTeamWithOrWithoutTheUserTeam(boolean withUserTeam) {
        League league = withUserTeam ? MoraleLeagues.eightTeamsWithUser() : MoraleLeagues.eightTeamsWithoutUser();
        Season season = Season.started(league);

        simulator.simulateRound(season);

        List<String> teamNames = MoraleLeagues.namesOfTheTeams(league);
        assertThat(season.cup().closedTurns()).isNotEmpty();
        assertThat(season.morale().teams()).containsOnlyKeys(teamNames);
    }
}
