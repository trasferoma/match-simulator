package org.tasktelemetry.matchsimulator.calibration.league;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.stream.IntStream;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.league.generation.LeagueFactory;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.MatchResult;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.simulation.LeagueSimulator;
import org.tasktelemetry.matchsimulator.league.standings.Standings;
import org.tasktelemetry.matchsimulator.league.standings.StandingsCalculator;
import org.tasktelemetry.matchsimulator.league.standings.StandingsRow;

@Tag("calibration")
class FullSeasonCoherenceTest {

    private static final long SEED = 20261208L;
    private static final int DIVISION_COUNT = 3;
    private static final int ROUNDS_PER_SEASON = 38;

    private static Season season;

    @BeforeAll
    static void playTheWholeSeason() {
        League league = LeagueFactory.standard().generated(SEED);
        season = new Season(league);
        LeagueSimulator.standard().simulateSeason(season);
    }

    @Test
    void theDefaultProfileHasThreeDivisionsPlayedOverThirtyEightRounds() {
        League league = season.league();

        assertThat(league.groups()).hasSize(DIVISION_COUNT);
        assertThat(season.isOver()).isTrue();
        assertThat(season.closedRoundCount()).isEqualTo(ROUNDS_PER_SEASON);
    }

    @Test
    void everyTeamPlaysThirtyEightMatchesAndTheClassificationIsComplete() {
        for (LeagueGroup group : season.league().groups()) {
            Standings standings = new StandingsCalculator().calculate(season, group);

            List<StandingsRow> rows = standings.rows();
            List<Integer> positions = rows.stream()
                    .map(StandingsRow::position)
                    .toList();
            List<Integer> expectedPositions = IntStream.rangeClosed(1, group.teams().size())
                    .boxed()
                    .toList();
            assertThat(positions).as("positions of %s", group.groupId()).isEqualTo(expectedPositions);
            assertThat(rows).as("rows of %s", group.groupId())
                    .allSatisfy(row -> assertThat(row.played()).isEqualTo(ROUNDS_PER_SEASON));
            assertThat(rows).extracting(StandingsRow::teamName)
                    .containsExactlyInAnyOrderElementsOf(group.teamNames());
            List<MatchResult> results = season.resultsOf(group);
            for (StandingsRow row : rows) {
                long matchesInTheResults = results.stream()
                        .filter(result -> result.home().equals(row.teamName()) || result.away().equals(row.teamName()))
                        .count();
                assertThat(matchesInTheResults).as("results of %s", row.teamName()).isEqualTo(ROUNDS_PER_SEASON);
            }
        }
    }

    @Test
    void goalsForEqualGoalsAgainstAndWinsEqualLossesInEveryDivision() {
        for (LeagueGroup group : season.league().groups()) {
            List<StandingsRow> rows = new StandingsCalculator().calculate(season, group).rows();

            int goalsFor = rows.stream().mapToInt(StandingsRow::goalsFor).sum();
            int goalsAgainst = rows.stream().mapToInt(StandingsRow::goalsAgainst).sum();
            int wins = rows.stream().mapToInt(StandingsRow::wins).sum();
            int losses = rows.stream().mapToInt(StandingsRow::losses).sum();
            int goalsOfTheResults = season.resultsOf(group).stream()
                    .mapToInt(result -> result.homeGoals() + result.awayGoals())
                    .sum();
            assertThat(goalsFor).as("goals of %s", group.groupId()).isEqualTo(goalsAgainst);
            assertThat(goalsFor).as("goals of %s against the results", group.groupId())
                    .isEqualTo(goalsOfTheResults);
            assertThat(wins).as("wins and losses of %s", group.groupId()).isEqualTo(losses);
        }
    }

    @Test
    void totalPointsMatchWinsAndDrawsAndTheMatchesOfTheSeason() {
        for (LeagueGroup group : season.league().groups()) {
            List<StandingsRow> rows = new StandingsCalculator().calculate(season, group).rows();
            List<MatchResult> results = season.resultsOf(group);

            int totalPoints = rows.stream().mapToInt(StandingsRow::points).sum();
            int pointsFromRows = rows.stream().mapToInt(row -> 3 * row.wins() + row.draws()).sum();
            long draws = results.stream()
                    .filter(result -> result.homeGoals() == result.awayGoals())
                    .count();
            long decided = results.size() - draws;
            assertThat(totalPoints).as("points of %s", group.groupId()).isEqualTo(pointsFromRows);
            assertThat((long) totalPoints).isEqualTo(3 * decided + 2 * draws);
            assertThat(results).hasSize(group.teams().size() * (group.teams().size() - 1));
        }
    }

    @Test
    void rowsAreOrderedByPointsDescending() {
        for (LeagueGroup group : season.league().groups()) {
            List<StandingsRow> rows = new StandingsCalculator().calculate(season, group).rows();

            List<Integer> points = rows.stream()
                    .map(StandingsRow::points)
                    .toList();
            assertThat(points).as("points of %s", group.groupId()).isSortedAccordingTo(
                    (first, second) -> Integer.compare(second, first));
        }
    }
}
