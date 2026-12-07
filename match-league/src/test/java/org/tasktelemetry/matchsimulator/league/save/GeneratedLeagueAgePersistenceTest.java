package org.tasktelemetry.matchsimulator.league.save;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayInputStream;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.league.generation.LeagueFactory;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.simulation.LeagueSimulator;

class GeneratedLeagueAgePersistenceTest {

    private final SeasonReader reader = new SeasonReader();

    @Test
    void everyPlayerOfTheBundledLeagueKeepsAgeAndValuesAfterSavingAndReading() {
        League league = bundledLeagueWithUserTeam();

        Season resumed = roundTrip(new Season(league));

        assertThat(resumed.league()).isEqualTo(league);
        assertThat(playersOf(resumed.league())).isEqualTo(playersOf(league));
    }

    @Test
    void theGeneratedAgesAreNotAllTheSameSoTheSavedOnesAreNotTheDefault() {
        League league = bundledLeagueWithUserTeam();

        Season resumed = roundTrip(new Season(league));

        List<Integer> resumedAges = agesOf(resumed.league());
        assertThat(resumedAges).isEqualTo(agesOf(league));
        assertThat(resumedAges.stream().distinct().count()).isGreaterThan(1);
    }

    @Test
    void theReadSeasonPlaysARoundWithTheSameResultsAsTheSeasonInMemory() {
        Season inMemory = new Season(bundledLeagueWithUserTeam());
        Season resumed = roundTrip(inMemory);
        LeagueSimulator simulator = LeagueSimulator.standard();

        simulator.simulateRound(inMemory);
        simulator.simulateRound(resumed);

        assertThat(resumed.closedRoundCount()).isEqualTo(1);
        assertThat(resumed.closedResults()).isEqualTo(inMemory.closedResults());
    }

    private League bundledLeagueWithUserTeam() {
        League league = LeagueFactory.standard().bundled();
        String userTeam = league.groups().get(0).teams().get(0).name();
        return league.withUserTeam(userTeam);
    }

    private Season roundTrip(Season season) {
        byte[] saved = SeasonSaveRoundTripTest.save(season);
        return reader.read(new ByteArrayInputStream(saved));
    }

    private List<Player> playersOf(League league) {
        List<Player> players = new ArrayList<>();
        for (LeagueGroup group : league.groups()) {
            for (LeagueTeam team : group.teams()) {
                players.addAll(team.squad().players());
            }
        }
        return players;
    }

    private List<Integer> agesOf(League league) {
        return playersOf(league).stream()
                .map(Player::age)
                .toList();
    }
}
