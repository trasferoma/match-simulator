package org.tasktelemetry.matchsimulator.league.calendar;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.tasktelemetry.matchsimulator.league.model.Fixture;
import org.tasktelemetry.matchsimulator.league.model.SeasonCalendar;

class CalendarBuilderTest {

    private final CalendarBuilder builder = new CalendarBuilder();

    @ParameterizedTest
    @ValueSource(ints = {2, 4, 6, 20, 40})
    void everyTeamPlaysExactlyOnceInEveryRound(int teamCount) {
        List<String> teams = namesOf(teamCount);

        SeasonCalendar calendar = builder.build(teams, 42L);

        assertThat(calendar.roundCount()).isEqualTo(2 * (teamCount - 1));
        for (int round = 1; round <= calendar.roundCount(); round++) {
            List<Fixture> fixtures = calendar.fixturesOf(round);
            assertThat(fixtures).hasSize(teamCount / 2);
            assertThat(teamsPlayingIn(fixtures)).containsExactlyInAnyOrderElementsOf(teams);
        }
    }

    @ParameterizedTest
    @ValueSource(ints = {2, 4, 6, 20, 40})
    void everyOrderedPairOfTeamsMeetsExactlyOnce(int teamCount) {
        SeasonCalendar calendar = builder.build(namesOf(teamCount), 42L);

        List<Fixture> allFixtures = allFixturesOf(calendar);

        assertThat(allFixtures).hasSize(teamCount * (teamCount - 1));
        assertThat(allFixtures).doesNotHaveDuplicates();
    }

    @ParameterizedTest
    @ValueSource(ints = {2, 4, 6, 20, 40})
    void theSecondLegMirrorsTheFirstWithVenuesReversed(int teamCount) {
        SeasonCalendar calendar = builder.build(namesOf(teamCount), 42L);
        int firstLegLength = teamCount - 1;

        for (int round = 1; round <= firstLegLength; round++) {
            List<Fixture> firstLegRound = calendar.fixturesOf(round);
            List<Fixture> secondLegRound = calendar.fixturesOf(firstLegLength + round);
            List<Fixture> reversedFirstLegRound = firstLegRound.stream()
                    .map(fixture -> new Fixture(fixture.away(), fixture.home()))
                    .toList();
            assertThat(secondLegRound).containsExactlyElementsOf(reversedFirstLegRound);
        }
    }

    @ParameterizedTest
    @ValueSource(ints = {4, 6, 20, 40})
    void firstLegHasExactlyTwoLessBreaksThanTeams(int teamCount) {
        List<String> teams = namesOf(teamCount);
        SeasonCalendar calendar = builder.build(teams, 42L);

        int breaks = teams.stream()
                .mapToInt(team -> countFirstLegBreaks(calendar, team, teamCount - 1))
                .sum();

        assertThat(breaks).isEqualTo(teamCount - 2);
    }

    @Test
    void twoTeamsPlayOneMatchPerLegWithVenuesSwapped() {
        SeasonCalendar calendar = builder.build(List.of("A", "B"), 1L);

        assertThat(calendar.roundCount()).isEqualTo(2);
        Fixture first = calendar.fixturesOf(1).get(0);
        Fixture second = calendar.fixturesOf(2).get(0);
        assertThat(second).isEqualTo(new Fixture(first.away(), first.home()));
    }

    @Test
    void sameTeamsAndSeedGiveTheSameCalendar() {
        List<String> teams = namesOf(20);

        SeasonCalendar first = builder.build(teams, 42L);
        SeasonCalendar second = builder.build(teams, 42L);

        assertThat(second).isEqualTo(first);
    }

    @Test
    void differentSeedsGiveDifferentCalendars() {
        List<String> teams = namesOf(20);

        SeasonCalendar first = builder.build(teams, 42L);
        SeasonCalendar second = builder.build(teams, 43L);

        assertThat(second).isNotEqualTo(first);
    }

    @Test
    void theOrderOfTheInputTeamsIsPartOfTheInput() {
        List<String> teams = namesOf(20);
        List<String> reversedTeams = new ArrayList<>(teams);
        Collections.reverse(reversedTeams);

        SeasonCalendar original = builder.build(teams, 42L);
        SeasonCalendar reversed = builder.build(reversedTeams, 42L);

        assertThat(reversed).isNotEqualTo(original);
    }

    @Test
    void doesNotModifyTheInputList() {
        List<String> teams = namesOf(6);
        List<String> copy = List.copyOf(teams);

        builder.build(teams, 42L);

        assertThat(teams).isEqualTo(copy);
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 3, 5, 19})
    void rejectsAnOddNumberOfTeams(int teamCount) {
        List<String> teams = namesOf(teamCount);

        assertThatIllegalArgumentException().isThrownBy(() -> builder.build(teams, 1L))
                .withMessageContaining("even")
                .withMessageContaining(String.valueOf(teamCount));
    }

    @Test
    void rejectsAnEmptyList() {
        assertThatIllegalArgumentException().isThrownBy(() -> builder.build(List.of(), 1L))
                .withMessageContaining("at least 2");
    }

    @Test
    void rejectsDuplicateNames() {
        List<String> teams = List.of("A", "B", "C", "A");

        assertThatIllegalArgumentException().isThrownBy(() -> builder.build(teams, 1L))
                .withMessage("duplicate team name: A");
    }

    @Test
    void rejectsBlankNames() {
        List<String> teams = List.of("A", " ");

        assertThatIllegalArgumentException().isThrownBy(() -> builder.build(teams, 1L))
                .withMessage("team name must not be blank");
    }

    @Test
    void rejectsEmptyNames() {
        List<String> teams = List.of("A", "");

        assertThatIllegalArgumentException().isThrownBy(() -> builder.build(teams, 1L))
                .withMessage("team name must not be blank");
    }

    @Test
    void rejectsNullNames() {
        List<String> teams = new ArrayList<>(List.of("A", "B"));
        teams.set(1, null);

        assertThatNullPointerException().isThrownBy(() -> builder.build(teams, 1L))
                .withMessage("team name must not be null");
    }

    @Test
    void rejectsANullList() {
        assertThatNullPointerException().isThrownBy(() -> builder.build(null, 1L))
                .withMessage("teamNames must not be null");
    }

    private List<String> namesOf(int teamCount) {
        return IntStream.rangeClosed(1, teamCount)
                .mapToObj(number -> "Team " + number)
                .toList();
    }

    private List<String> teamsPlayingIn(List<Fixture> fixtures) {
        List<String> teams = new ArrayList<>();
        for (Fixture fixture : fixtures) {
            teams.add(fixture.home());
            teams.add(fixture.away());
        }
        return teams;
    }

    private List<Fixture> allFixturesOf(SeasonCalendar calendar) {
        List<Fixture> fixtures = new ArrayList<>();
        for (int round = 1; round <= calendar.roundCount(); round++) {
            fixtures.addAll(calendar.fixturesOf(round));
        }
        return fixtures;
    }

    private int countFirstLegBreaks(SeasonCalendar calendar, String team, int firstLegLength) {
        int breaks = 0;
        boolean previousAtHome = false;
        for (int round = 1; round <= firstLegLength; round++) {
            boolean atHome = playsAtHome(calendar.fixturesOf(round), team);
            if (round > 1 && atHome == previousAtHome) {
                breaks++;
            }
            previousAtHome = atHome;
        }
        return breaks;
    }

    private boolean playsAtHome(List<Fixture> fixtures, String team) {
        return fixtures.stream().anyMatch(fixture -> fixture.home().equals(team));
    }
}
