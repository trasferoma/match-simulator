package org.tasktelemetry.matchsimulator.league.standings;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.league.model.TeamTier;
import org.tasktelemetry.matchsimulator.league.seed.SeedMixer;

class StandingsTieBreakerTest {

    private static final long SEED = 42L;

    private final StandingsTieBreaker tieBreaker = new StandingsTieBreaker();

    @Test
    void pointsComeBeforeGoalDifference() {
        StandingsRow morePoints = row("more points", 4, 1, 1);
        StandingsRow betterDifference = row("better difference", 3, 9, 0);

        List<StandingsRow> ordered = tieBreaker.order(List.of(betterDifference, morePoints), SEED);

        assertThat(namesOf(ordered)).containsExactly("more points", "better difference");
    }

    @Test
    void goalDifferenceComesBeforeGoalsFor() {
        StandingsRow betterDifference = row("better difference", 3, 3, 1);
        StandingsRow moreGoals = row("more goals", 3, 8, 7);

        List<StandingsRow> ordered = tieBreaker.order(List.of(moreGoals, betterDifference), SEED);

        assertThat(namesOf(ordered)).containsExactly("better difference", "more goals");
    }

    @Test
    void goalsForComeBeforeTheLot() {
        List<StandingsRow> tiedByLot = List.of(row("x", 3, 2, 2), row("y", 3, 2, 2));
        String lotWinner = namesOf(tieBreaker.order(tiedByLot, SEED)).get(0);
        String lotLoser = lotWinner.equals("x") ? "y" : "x";
        StandingsRow moreGoals = row(lotLoser, 3, 5, 5);
        StandingsRow fewerGoals = row(lotWinner, 3, 2, 2);

        List<StandingsRow> ordered = tieBreaker.order(List.of(fewerGoals, moreGoals), SEED);

        assertThat(namesOf(ordered)).containsExactly(lotLoser, lotWinner);
    }

    @Test
    void completeTiesAreOrderedByTheLotKeyOfTheSeed() {
        List<StandingsRow> tied = List.of(row("Roma", 1, 1, 1), row("Milan", 1, 1, 1), row("Torino", 1, 1, 1),
                row("Genoa", 1, 1, 1));

        List<StandingsRow> ordered = tieBreaker.order(tied, SEED);

        List<String> expected = tied.stream()
                .sorted(Comparator.comparingLong(this::lotKeyOf))
                .map(StandingsRow::teamName)
                .toList();
        assertThat(namesOf(ordered)).isEqualTo(expected);
    }

    @Test
    void theOrderDoesNotDependOnTheOrderInWhichTheRowsArrive() {
        List<StandingsRow> rows = List.of(row("Roma", 1, 1, 1), row("Milan", 1, 1, 1), row("Torino", 1, 1, 1),
                row("Genoa", 4, 1, 0), row("Lecce", 1, 1, 1));
        List<StandingsRow> reversed = new ArrayList<>(rows);
        Collections.reverse(reversed);

        List<StandingsRow> fromRows = tieBreaker.order(rows, SEED);
        List<StandingsRow> fromReversed = tieBreaker.order(reversed, SEED);

        assertThat(namesOf(fromReversed)).isEqualTo(namesOf(fromRows));
    }

    @Test
    void theLotOfTwoTeamsDoesNotChangeWhenAThirdTeamJoinsTheGroup() {
        StandingsRow roma = row("Roma", 0, 0, 0);
        StandingsRow milan = row("Milan", 0, 0, 0);
        StandingsRow torino = row("Torino", 0, 0, 0);

        List<String> pair = namesOf(tieBreaker.order(List.of(roma, milan), SEED));
        List<String> trio = namesOf(tieBreaker.order(List.of(roma, milan, torino), SEED));

        List<String> pairInsideTrio = trio.stream()
                .filter(pair::contains)
                .toList();
        assertThat(pairInsideTrio).isEqualTo(pair);
    }

    @Test
    void teamsWithTheSameLotKeyAreOrderedByName() {
        StandingsRow second = row("BB", 0, 0, 0);
        StandingsRow first = row("Aa", 0, 0, 0);

        List<StandingsRow> ordered = tieBreaker.order(List.of(second, first), SEED);

        assertThat(lotKeyOf(first)).isEqualTo(lotKeyOf(second));
        assertThat(namesOf(ordered)).containsExactly("Aa", "BB");
    }

    private long lotKeyOf(StandingsRow row) {
        long nameKey = SeedMixer.ofText(row.teamName());
        return SeedMixer.mix(SEED, nameKey);
    }

    private List<String> namesOf(List<StandingsRow> rows) {
        return rows.stream()
                .map(StandingsRow::teamName)
                .toList();
    }

    private StandingsRow row(String name, int points, int goalsFor, int goalsAgainst) {
        return new StandingsRow(1, name, TeamTier.MEDIUM, 0, 0, 0, 0, goalsFor, goalsAgainst, points);
    }
}
