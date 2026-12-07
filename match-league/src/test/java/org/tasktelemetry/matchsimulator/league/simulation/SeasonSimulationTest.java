package org.tasktelemetry.matchsimulator.league.simulation;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.league.generation.AgeProfile;
import org.tasktelemetry.matchsimulator.league.generation.DivisionProfile;
import org.tasktelemetry.matchsimulator.league.generation.LeagueFactory;
import org.tasktelemetry.matchsimulator.league.generation.LeagueProfile;
import org.tasktelemetry.matchsimulator.league.generation.TierBand;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.MatchResult;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.model.TeamTier;

class SeasonSimulationTest {

    private static final long LEAGUE_SEED = 2026L;
    private static final int TEAMS_PER_GROUP = 6;

    private final LeagueSimulator simulator = LeagueSimulator.standard();

    @Test
    void aWholeSeasonClosesEveryRoundWithEveryMatchPlayedOnce() {
        Season season = new Season(smallLeague());

        simulator.simulateSeason(season);

        assertThat(season.isOver()).isTrue();
        int roundCount = 2 * (TEAMS_PER_GROUP - 1);
        assertThat(season.closedRoundCount()).isEqualTo(roundCount);
        for (LeagueGroup group : season.league().groups()) {
            assertThat(season.resultsOf(group)).hasSize(TEAMS_PER_GROUP * (TEAMS_PER_GROUP - 1));
        }
    }

    @Test
    void everyTeamPlaysEveryOtherTeamAtHomeAndAway() {
        Season season = new Season(smallLeague());

        simulator.simulateSeason(season);

        for (LeagueGroup group : season.league().groups()) {
            List<String> names = group.teamNames();
            List<MatchResult> results = season.resultsOf(group);
            for (String home : names) {
                for (String away : names) {
                    if (!home.equals(away)) {
                        long played = results.stream()
                                .filter(result -> result.home().equals(home) && result.away().equals(away))
                                .count();
                        assertThat(played).isEqualTo(1);
                    }
                }
            }
        }
    }

    @Test
    void goalsAndPointsAreCoherentWithTheResults() {
        Season season = new Season(smallLeague());

        simulator.simulateSeason(season);

        for (LeagueGroup group : season.league().groups()) {
            List<MatchResult> results = season.resultsOf(group);
            int goalsFor = results.stream().mapToInt(MatchResult::homeGoals).sum();
            int goalsAgainst = results.stream().mapToInt(MatchResult::awayGoals).sum();
            long decided = results.stream().filter(result -> result.homeGoals() != result.awayGoals()).count();
            long drawn = results.size() - decided;
            int pointsGiven = (int) (3 * decided + 2 * drawn);
            int pointsFromTeams = group.teamNames().stream()
                    .mapToInt(name -> pointsOf(name, results))
                    .sum();
            assertThat(goalsFor + goalsAgainst).isGreaterThan(0);
            assertThat(pointsFromTeams).isEqualTo(pointsGiven);
        }
    }

    @Test
    void simulatingTwiceTheSameLeagueGivesTheSameSeason() {
        Season first = new Season(smallLeague());
        Season second = new Season(smallLeague());

        simulator.simulateSeason(first);
        LeagueSimulator.standard().simulateSeason(second);

        assertThat(second.closedResults()).isEqualTo(first.closedResults());
    }

    @Test
    void roundByRoundGivesTheSameSeasonAsTheWholeSeason() {
        Season whole = new Season(smallLeague());
        Season stepped = new Season(smallLeague());

        simulator.simulateSeason(whole);
        while (!stepped.isOver()) {
            simulator.simulateRound(stepped);
        }

        assertThat(stepped.closedResults()).isEqualTo(whole.closedResults());
    }

    private static int pointsOf(String teamName, List<MatchResult> results) {
        int points = 0;
        for (MatchResult result : results) {
            points += pointsFor(teamName, result);
        }
        return points;
    }

    private static int pointsFor(String teamName, MatchResult result) {
        boolean isHome = result.home().equals(teamName);
        boolean isAway = result.away().equals(teamName);
        if (!isHome && !isAway) {
            return 0;
        }
        if (result.homeGoals() == result.awayGoals()) {
            return 1;
        }
        boolean homeWon = result.homeGoals() > result.awayGoals();
        return homeWon == isHome ? 3 : 0;
    }

    private static League smallLeague() {
        TierBand strong = new TierBand(TeamTier.STRONG, 2, 70, 76);
        TierBand medium = new TierBand(TeamTier.MEDIUM, 2, 62, 69);
        TierBand weak = new TierBand(TeamTier.WEAK, 2, 55, 61);
        DivisionProfile division = new DivisionProfile("A", 2, List.of(strong, medium, weak), 0);
        AgeProfile ageProfile = AgeProfile.defaults();
        LeagueProfile profile = new LeagueProfile(List.of(division), 3, 40, 70, ageProfile);
        return LeagueFactory.standard().create(profile, LEAGUE_SEED);
    }
}
