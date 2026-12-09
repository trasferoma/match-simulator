package org.tasktelemetry.matchsimulator.league.transition;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.league.TestSquads;
import org.tasktelemetry.matchsimulator.league.calendar.CalendarBuilder;
import org.tasktelemetry.matchsimulator.league.model.Fixture;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;
import org.tasktelemetry.matchsimulator.league.model.MatchResult;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.model.SeasonCalendar;
import org.tasktelemetry.matchsimulator.league.model.TeamTier;
import org.tasktelemetry.matchsimulator.league.standings.StandingsCalculator;

class MovementPlannerTest {

    private static final long SEED = 11L;
    private static final int ROUNDS = 10;

    private static final Division SERIES_A = new Division("A", 1,
            List.of("A4", "A2", "A6", "A1", "A3", "A5"));
    private static final Division SERIES_B = new Division("B", 1,
            List.of("B3", "B5", "B1", "B6", "B2", "B4"));
    private static final Division SERIES_C = new Division("C", 1,
            List.of("C2", "C6", "C4", "C1", "C5", "C3"));
    private static final Division SECOND_GROUP_OF_A = new Division("A", 2,
            List.of("Z1", "Z2", "Z3", "Z4", "Z5", "Z6"));

    private final MovementPlanner planner = new MovementPlanner();
    private final CalendarBuilder calendarBuilder = new CalendarBuilder();

    @Test
    void thePromotedAreTheFirstTwoOfTheLowerSeriesAndTheRelegatedTheLastTwoOfTheUpperOneInPositionOrder() {
        Season season = finishedSeason(SERIES_A, SERIES_B, SERIES_C);

        SeasonMovements movements = planner.plan(season);

        assertThat(movements.movements())
                .extracting(TeamMovement::teamName, TeamMovement::fromDivision, TeamMovement::toDivision,
                        TeamMovement::finalPosition, TeamMovement::kind)
                .containsExactly(
                        tuple("A3", "A", "B", 5, MovementKind.RELEGATED),
                        tuple("A5", "A", "B", 6, MovementKind.RELEGATED),
                        tuple("B3", "B", "A", 1, MovementKind.PROMOTED),
                        tuple("B5", "B", "A", 2, MovementKind.PROMOTED),
                        tuple("B2", "B", "C", 5, MovementKind.RELEGATED),
                        tuple("B4", "B", "C", 6, MovementKind.RELEGATED),
                        tuple("C2", "C", "B", 1, MovementKind.PROMOTED),
                        tuple("C6", "C", "B", 2, MovementKind.PROMOTED));
    }

    @Test
    void whoStaysInTheSeriesHasNoMovement() {
        Season season = finishedSeason(SERIES_A, SERIES_B, SERIES_C);

        SeasonMovements movements = planner.plan(season);

        assertThat(movements.movementOf("A4")).isEmpty();
        assertThat(movements.movementOf("B1")).isEmpty();
        assertThat(movements.movementOf("C3")).isEmpty();
    }

    @Test
    void theNumberOfTeamsPerGroupDoesNotChange() {
        Season season = finishedSeason(SERIES_A, SERIES_B, SERIES_C);

        NewGroupsPlan plan = planner.planGroups(season);

        assertThat(plan.groups()).extracting(PlannedGroup::division).containsExactly("A", "B", "C");
        assertThat(plan.groups()).allSatisfy(group -> assertThat(group.teams()).hasSize(6));
    }

    @Test
    void inTheNewGroupsWhoStaysComesFirstThenWhoArrivesFromAboveThenWhoArrivesFromBelow() {
        Season season = finishedSeason(SERIES_A, SERIES_B, SERIES_C);

        NewGroupsPlan plan = planner.planGroups(season);

        assertThat(namesOf(plan.groupOf("A"))).containsExactly("A1", "A2", "A4", "A6", "B3", "B5");
        assertThat(namesOf(plan.groupOf("B"))).containsExactly("B1", "B6", "A3", "A5", "C2", "C6");
        assertThat(namesOf(plan.groupOf("C"))).containsExactly("C1", "C3", "C4", "C5", "B2", "B4");
    }

    @Test
    void thePromotedGetTheTierOfPromotedTheRelegatedTheTierOfRelegatedAndTheOthersKeepTheirs() {
        Season season = finishedSeason(SERIES_A, SERIES_B, SERIES_C);

        NewGroupsPlan plan = planner.planGroups(season);

        assertThat(plan.groupOf("B").teams())
                .extracting(PlannedTeam::teamName, PlannedTeam::tier)
                .containsExactly(
                        tuple("B1", TeamTier.MEDIUM),
                        tuple("B6", TeamTier.MEDIUM),
                        tuple("A3", TeamTier.STRONG),
                        tuple("A5", TeamTier.STRONG),
                        tuple("C2", TeamTier.WEAK),
                        tuple("C6", TeamTier.WEAK));
        assertThat(plan.groupOf("A").teams())
                .extracting(PlannedTeam::tier)
                .containsExactly(TeamTier.MEDIUM, TeamTier.MEDIUM, TeamTier.MEDIUM, TeamTier.MEDIUM,
                        TeamTier.WEAK, TeamTier.WEAK);
    }

    @Test
    void aProfileWithAnotherCountAndTiersIsApplied() {
        MovementProfile profile = new MovementProfile(3, TeamTier.MEDIUM, TeamTier.WEAK);
        MovementPlanner customPlanner = new MovementPlanner(profile, new StandingsCalculator());
        Season season = finishedSeason(SERIES_A, SERIES_B);

        SeasonMovements movements = customPlanner.plan(season);
        NewGroupsPlan plan = customPlanner.planGroups(season);

        assertThat(movements.movements()).hasSize(6);
        assertThat(plan.groupOf("A").teams())
                .extracting(PlannedTeam::teamName, PlannedTeam::tier)
                .containsExactly(
                        tuple("A2", TeamTier.MEDIUM),
                        tuple("A4", TeamTier.MEDIUM),
                        tuple("A6", TeamTier.MEDIUM),
                        tuple("B3", TeamTier.MEDIUM),
                        tuple("B5", TeamTier.MEDIUM),
                        tuple("B1", TeamTier.MEDIUM));
        assertThat(plan.groupOf("B").teams())
                .extracting(PlannedTeam::teamName, PlannedTeam::tier)
                .contains(tuple("A1", TeamTier.WEAK), tuple("A3", TeamTier.WEAK), tuple("A5", TeamTier.WEAK));
    }

    @Test
    void aLeagueWithASingleSeriesHasNoMovementAndKeepsItsGroup() {
        Season season = finishedSeason(SERIES_A);

        SeasonMovements movements = planner.plan(season);
        NewGroupsPlan plan = planner.planGroups(season);

        assertThat(movements.movements()).isEmpty();
        assertThat(namesOf(plan.groupOf("A"))).containsExactly("A1", "A2", "A3", "A4", "A5", "A6");
        assertThat(plan.groupOf("A").teams()).extracting(PlannedTeam::tier).containsOnly(TeamTier.MEDIUM);
    }

    @Test
    void aSeriesWithMoreThanOneGroupIsRejectedNamingTheSeries() {
        Season season = finishedSeason(SERIES_A, SECOND_GROUP_OF_A, SERIES_B);

        assertThatThrownBy(() -> planner.plan(season))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("series A");
        assertThatThrownBy(() -> planner.planGroups(season))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("series A");
    }

    @Test
    void aSeasonNotFinishedIsRejected() {
        Season season = new Season(leagueOf(SERIES_A, SERIES_B));

        assertThatThrownBy(() -> planner.plan(season))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("finished season");
        assertThatThrownBy(() -> planner.planGroups(season))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("finished season");
    }

    @Test
    void aCountBelowOneOrAboveHalfTheTeamsOfTheSeriesIsRejected() {
        Season season = finishedSeason(SERIES_A, SERIES_B);

        assertThatThrownBy(() -> plannerMoving(0).plan(season))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("series A")
                .hasMessageContaining("was 0");
        assertThatThrownBy(() -> plannerMoving(4).planGroups(season))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("series A")
                .hasMessageContaining("was 4");
    }

    @Test
    void theSameSeasonGivesTheSameMovementsAndTheSameGroups() {
        Season season = finishedSeason(SERIES_A, SERIES_B, SERIES_C);

        assertThat(planner.plan(season)).isEqualTo(planner.plan(season));
        assertThat(planner.planGroups(season)).isEqualTo(planner.planGroups(season));
    }

    @Test
    void aNullSeasonIsRejected() {
        assertThatThrownBy(() -> planner.plan(null))
                .isInstanceOf(NullPointerException.class)
                .hasMessageContaining("season");
    }

    private MovementPlanner plannerMoving(int count) {
        MovementProfile profile = new MovementProfile(count, TeamTier.WEAK, TeamTier.STRONG);
        return new MovementPlanner(profile, new StandingsCalculator());
    }

    private List<String> namesOf(PlannedGroup group) {
        return group.teams().stream()
                .map(PlannedTeam::teamName)
                .toList();
    }

    private Season finishedSeason(Division... divisions) {
        League league = leagueOf(divisions);
        Map<String, Integer> finalRankOf = finalRanksOf(divisions);
        List<List<MatchResult>> rounds = IntStream.rangeClosed(1, ROUNDS)
                .mapToObj(round -> resultsOfRound(round, league, finalRankOf))
                .toList();
        return new Season(league, rounds);
    }

    private League leagueOf(Division... divisions) {
        List<LeagueGroup> groups = List.of(divisions).stream()
                .map(this::groupOf)
                .toList();
        return new League(SEED, groups, null);
    }

    private LeagueGroup groupOf(Division division) {
        List<String> names = division.finalOrder().stream()
                .sorted()
                .toList();
        List<LeagueTeam> teams = names.stream()
                .map(name -> TestSquads.team(name, TeamTier.MEDIUM))
                .toList();
        SeasonCalendar calendar = calendarBuilder.build(names, SEED);
        return new LeagueGroup(division.name(), division.index(), teams, calendar);
    }

    private Map<String, Integer> finalRanksOf(Division... divisions) {
        Map<String, Integer> finalRankOf = new LinkedHashMap<>();
        for (Division division : divisions) {
            List<String> finalOrder = division.finalOrder();
            for (int rank = 0; rank < finalOrder.size(); rank++) {
                finalRankOf.put(finalOrder.get(rank), rank);
            }
        }
        return finalRankOf;
    }

    private List<MatchResult> resultsOfRound(int round, League league, Map<String, Integer> finalRankOf) {
        return league.groups().stream()
                .flatMap(group -> group.calendar().fixturesOf(round).stream())
                .map(fixture -> resultOf(round, fixture, finalRankOf))
                .toList();
    }

    private MatchResult resultOf(int round, Fixture fixture, Map<String, Integer> finalRankOf) {
        int homeRank = finalRankOf.get(fixture.home());
        int awayRank = finalRankOf.get(fixture.away());
        boolean homeWins = homeRank < awayRank;
        int homeGoals = homeWins ? 1 : 0;
        int awayGoals = homeWins ? 0 : 1;
        return new MatchResult(round, fixture.home(), fixture.away(), homeGoals, awayGoals);
    }

    private record Division(String name, int index, List<String> finalOrder) {
    }
}
