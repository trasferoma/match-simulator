package org.tasktelemetry.matchsimulator.league.standings;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.league.TestSquads;
import org.tasktelemetry.matchsimulator.league.model.Fixture;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;
import org.tasktelemetry.matchsimulator.league.model.MatchResult;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.model.TeamTier;
import org.tasktelemetry.matchsimulator.league.seed.SeedMixer;

class StandingsCalculatorTest {

    private static final long SEED = 7L;

    private final StandingsCalculator calculator = new StandingsCalculator();

    @Test
    void withNoClosedRoundEveryTeamHasAZeroRow() {
        Season season = new Season(league(group()));

        Standings standings = calculator.calculate(season, groupOf(season));

        assertThat(standings.rows()).hasSize(4);
        assertThat(standings.rows()).extracting(StandingsRow::position).containsExactly(1, 2, 3, 4);
        assertThat(standings.rows()).extracting(StandingsRow::teamName).containsExactlyInAnyOrder("a", "b", "c", "d");
        assertThat(standings.rows()).extracting(StandingsRow::played).containsOnly(0);
        assertThat(standings.rows()).extracting(StandingsRow::points).containsOnly(0);
        assertThat(standings.rows()).extracting(StandingsRow::goalDifference).containsOnly(0);
        assertThat(standings.rows()).extracting(StandingsRow::tier).containsOnly(TeamTier.MEDIUM);
    }

    @Test
    void aWinIsWorthThreePointsADrawOneAndALossNone() {
        Season season = seasonWithRounds(List.of(round(1, 2, 0, 1, 1)));

        Standings standings = calculator.calculate(season, groupOf(season));

        StandingsRow winner = rowOf(standings, "a");
        assertThat(winner.position()).isEqualTo(1);
        assertThat(winner.played()).isEqualTo(1);
        assertThat(winner.wins()).isEqualTo(1);
        assertThat(winner.points()).isEqualTo(3);
        assertThat(winner.goalsFor()).isEqualTo(2);
        assertThat(winner.goalsAgainst()).isZero();
        StandingsRow loser = rowOf(standings, "b");
        assertThat(loser.position()).isEqualTo(4);
        assertThat(loser.losses()).isEqualTo(1);
        assertThat(loser.points()).isZero();
        assertThat(loser.goalDifference()).isEqualTo(-2);
        StandingsRow drawer = rowOf(standings, "c");
        assertThat(drawer.draws()).isEqualTo(1);
        assertThat(drawer.points()).isEqualTo(1);
    }

    @Test
    void teamsAreOrderedByPointsFirst() {
        Season season = seasonWithRounds(List.of(round(1, 0, 1, 3, 3)));

        Standings standings = calculator.calculate(season, groupOf(season));

        List<String> names = namesInOrder(standings);
        assertThat(names.get(0)).isEqualTo("b");
        assertThat(names.subList(1, 3)).containsExactlyInAnyOrder("c", "d");
        assertThat(names.get(3)).isEqualTo("a");
    }

    @Test
    void teamsOnTheSamePointsAreOrderedByGoalDifference() {
        Season season = seasonWithRounds(List.of(round(1, 1, 0, 3, 0)));

        Standings standings = calculator.calculate(season, groupOf(season));

        assertThat(standings.rows()).extracting(StandingsRow::teamName).containsExactly("c", "a", "b", "d");
    }

    @Test
    void teamsOnTheSamePointsAndGoalDifferenceAreOrderedByGoalsFor() {
        Season season = seasonWithRounds(List.of(round(1, 1, 0, 3, 2)));

        Standings standings = calculator.calculate(season, groupOf(season));

        assertThat(standings.rows()).extracting(StandingsRow::teamName).containsExactly("c", "a", "d", "b");
        assertThat(rowOf(standings, "a").goalDifference()).isEqualTo(rowOf(standings, "c").goalDifference());
    }

    @Test
    void theSameStandingsComeWhateverTheOrderOfTheResultsAndOfTheTeams() {
        List<MatchResult> firstRound = round(1, 1, 1, 0, 0);
        List<MatchResult> reversedFirstRound = new ArrayList<>(firstRound);
        Collections.reverse(reversedFirstRound);
        Season inOrder = seasonWithRounds(List.of(firstRound));
        Season reversed = seasonWithRounds(List.of(reversedFirstRound));
        LeagueGroup reorderedTeams = groupWithTeamsInReverse();
        Season withReorderedTeams = new Season(league(reorderedTeams), List.of(firstRound));

        List<String> expected = namesInOrder(calculator.calculate(inOrder, groupOf(inOrder)));

        assertThat(namesInOrder(calculator.calculate(reversed, groupOf(reversed)))).isEqualTo(expected);
        assertThat(namesInOrder(calculator.calculate(withReorderedTeams, groupOf(withReorderedTeams)))).isEqualTo(expected);
    }

    @Test
    void theLotIsTheSameEveryTimeForTheSameSeed() {
        Season season = new Season(league(group()));
        Season sameSeed = new Season(league(group()));

        List<String> first = namesInOrder(calculator.calculate(season, groupOf(season)));

        assertThat(namesInOrder(calculator.calculate(sameSeed, groupOf(sameSeed)))).isEqualTo(first);
        assertThat(namesInOrder(calculator.calculate(season, groupOf(season)))).isEqualTo(first);
    }

    @Test
    void withNoClosedRoundTheOrderIsTheLotOfTheLeagueSeed() {
        Season season = new Season(league(group()));

        List<String> ordered = namesInOrder(calculator.calculate(season, groupOf(season)));

        List<String> expected = group().teams().stream()
                .map(LeagueTeam::name)
                .sorted(Comparator.comparingLong(this::lotKeyOf))
                .toList();
        assertThat(ordered).isEqualTo(expected);
    }

    @Test
    void aGroupOfAnotherLeagueIsRefused() {
        Season season = new Season(league(group()));
        LeagueGroup foreign = TestSquads.groupOfFour("Z", 1, "z1", "z2", "z3", "z4");

        assertThatThrownBy(() -> calculator.calculate(season, foreign))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Z-1");
    }

    private long lotKeyOf(String teamName) {
        long nameKey = SeedMixer.ofText(teamName);
        return SeedMixer.mix(SEED, nameKey);
    }

    private StandingsRow rowOf(Standings standings, String teamName) {
        return standings.rows().stream()
                .filter(row -> row.teamName().equals(teamName))
                .findFirst()
                .orElseThrow();
    }

    private List<String> namesInOrder(Standings standings) {
        return standings.rows().stream()
                .map(StandingsRow::teamName)
                .toList();
    }

    private static LeagueGroup groupOf(Season season) {
        return season.league().groups().get(0);
    }

    private LeagueGroup group() {
        return TestSquads.groupOfFour("A", 1, "a", "b", "c", "d");
    }

    private LeagueGroup groupWithTeamsInReverse() {
        LeagueGroup original = group();
        List<LeagueTeam> reversedTeams = new ArrayList<>(original.teams());
        Collections.reverse(reversedTeams);
        return new LeagueGroup(original.division(), original.index(), reversedTeams, original.calendar());
    }

    private League league(LeagueGroup group) {
        return new League(SEED, List.of(group), null);
    }

    private Season seasonWithRounds(List<List<MatchResult>> rounds) {
        return new Season(league(group()), rounds);
    }

    private List<MatchResult> round(int round, int... goalsPerFixture) {
        List<Fixture> fixtures = group().calendar().fixturesOf(round);
        List<MatchResult> results = new ArrayList<>();
        for (int index = 0; index < fixtures.size(); index++) {
            Fixture fixture = fixtures.get(index);
            int homeGoals = goalsPerFixture[2 * index];
            int awayGoals = goalsPerFixture[2 * index + 1];
            results.add(new MatchResult(round, fixture.home(), fixture.away(), homeGoals, awayGoals));
        }
        return results;
    }
}
