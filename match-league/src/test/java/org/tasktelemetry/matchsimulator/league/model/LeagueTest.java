package org.tasktelemetry.matchsimulator.league.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.league.TestSquads;

class LeagueTest {

    private static final long SEED = 99L;

    @Test
    void fixtureRejectsNullBlankAndSameTeams() {
        assertThatNullPointerException().isThrownBy(() -> new Fixture(null, "B"))
                .withMessage("fixture home must not be null");
        assertThatNullPointerException().isThrownBy(() -> new Fixture("A", null))
                .withMessage("fixture away must not be null");
        assertThatThrownBy(() -> new Fixture(" ", "B"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("fixture home must not be blank");
        assertThatThrownBy(() -> new Fixture("A", ""))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("fixture away must not be blank");
        assertThatThrownBy(() -> new Fixture("A", "A"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("A");
    }

    @Test
    void calendarCountsRoundsAndReadsThemFromOne() {
        SeasonCalendar calendar = TestSquads.doubleRoundRobinOfFour("A", "B", "C", "D");

        assertThat(calendar.roundCount()).isEqualTo(6);
        assertThat(calendar.fixturesOf(1)).containsExactly(new Fixture("A", "B"), new Fixture("C", "D"));
        assertThat(calendar.fixturesOf(6)).containsExactly(new Fixture("D", "A"), new Fixture("C", "B"));
    }

    @Test
    void calendarRejectsRoundsOutsideItsRange() {
        SeasonCalendar calendar = TestSquads.doubleRoundRobinOfFour("A", "B", "C", "D");

        assertThatThrownBy(() -> calendar.fixturesOf(0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("round must be between 1 and 6, was 0");
        assertThatThrownBy(() -> calendar.fixturesOf(7))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("round must be between 1 and 6, was 7");
    }

    @Test
    void calendarCopiesItsRoundsAndRejectsNull() {
        List<Fixture> round = new ArrayList<>(List.of(new Fixture("A", "B")));
        List<List<Fixture>> rounds = new ArrayList<>(List.of(round));
        SeasonCalendar calendar = new SeasonCalendar(rounds);

        round.add(new Fixture("C", "D"));
        rounds.add(List.of());

        assertThat(calendar.roundCount()).isEqualTo(1);
        assertThat(calendar.fixturesOf(1)).containsExactly(new Fixture("A", "B"));
        assertThatNullPointerException().isThrownBy(() -> new SeasonCalendar(null))
                .withMessage("calendar rounds must not be null");
    }

    @Test
    void tiersCarryTheirAmbition() {
        assertThat(TeamTier.STRONG.ambition()).isEqualTo(Ambition.TITLE);
        assertThat(TeamTier.MEDIUM.ambition()).isEqualTo(Ambition.BEST_POSITION);
        assertThat(TeamTier.WEAK.ambition()).isEqualTo(Ambition.SURVIVAL);
    }

    @Test
    void leagueTeamTakesItsNameFromTheSquadAndRejectsNull() {
        LeagueTeam team = TestSquads.team("Alpha", TeamTier.WEAK);

        assertThat(team.name()).isEqualTo("Alpha");
        assertThatNullPointerException().isThrownBy(() -> new LeagueTeam(null, TeamTier.WEAK))
                .withMessage("league team squad must not be null");
        assertThatNullPointerException().isThrownBy(() -> new LeagueTeam(TestSquads.squad("Alpha"), null))
                .withMessage("league team tier must not be null");
    }

    @Test
    void groupBuildsItsIdFromDivisionAndIndex() {
        LeagueGroup group = TestSquads.groupOfFour("A", 2, "a1", "a2", "a3", "a4");

        assertThat(group.groupId()).isEqualTo("A-2");
        assertThat(group.teamNames()).containsExactly("a1", "a2", "a3", "a4");
    }

    @Test
    void groupRejectsInvalidDivisionAndIndexAndCopiesItsTeams() {
        SeasonCalendar calendar = TestSquads.doubleRoundRobinOfFour("a1", "a2", "a3", "a4");
        List<LeagueTeam> teams = new ArrayList<>(TestSquads.teams("a1", "a2", "a3", "a4"));

        assertThatThrownBy(() -> new LeagueGroup(" ", 1, teams, calendar))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("group division must not be blank");
        assertThatThrownBy(() -> new LeagueGroup("A", 0, teams, calendar))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("group index starts from 1, was 0");
        assertThatNullPointerException().isThrownBy(() -> new LeagueGroup("A", 1, null, calendar))
                .withMessage("group teams must not be null");
        assertThatNullPointerException().isThrownBy(() -> new LeagueGroup("A", 1, teams, null))
                .withMessage("group calendar must not be null");

        LeagueGroup group = new LeagueGroup("A", 1, teams, calendar);
        teams.clear();
        assertThat(group.teams()).hasSize(4);
    }

    @Test
    void matchResultRejectsInvalidRoundAndNegativeGoals() {
        assertThatThrownBy(() -> new MatchResult(0, "A", "B", 1, 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("result round starts from 1, was 0");
        assertThatThrownBy(() -> new MatchResult(1, "A", "B", -1, 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("result home goals must not be negative, was -1");
        assertThatThrownBy(() -> new MatchResult(1, "A", "B", 0, -2))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("result away goals must not be negative, was -2");
        assertThatNullPointerException().isThrownBy(() -> new MatchResult(1, null, "B", 0, 0))
                .withMessage("result home must not be null");
        assertThatNullPointerException().isThrownBy(() -> new MatchResult(1, "A", null, 0, 0))
                .withMessage("result away must not be null");
    }

    @Test
    void externalMatchResultRejectsNullTeams() {
        assertThatNullPointerException().isThrownBy(() -> new ExternalMatchResult(null, "B", 0, 0))
                .withMessage("external result home must not be null");
        assertThatNullPointerException().isThrownBy(() -> new ExternalMatchResult("A", null, 0, 0))
                .withMessage("external result away must not be null");
    }

    @Test
    void leagueKeepsGroupsInOrderWithoutUserTeam() {
        League league = twoGroupLeague();

        assertThat(league.seed()).isEqualTo(SEED);
        assertThat(league.groups()).extracting(LeagueGroup::groupId).containsExactly("A-1", "B-1");
        assertThat(league.userTeam()).isEmpty();
    }

    @Test
    void leagueRejectsNullGroupsAndEmptyGroups() {
        assertThatNullPointerException().isThrownBy(() -> new League(SEED, null, null))
                .withMessage("league groups must not be null");
        assertThatThrownBy(() -> new League(SEED, List.of(), null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("a league needs at least one group");
    }

    @Test
    void leagueCopiesItsGroups() {
        List<LeagueGroup> groups = new ArrayList<>(List.of(TestSquads.groupOfFour("A", 1, "a1", "a2", "a3", "a4")));
        League league = new League(SEED, groups, null);

        groups.clear();

        assertThat(league.groups()).hasSize(1);
    }

    @Test
    void leagueRejectsTeamNamesRepeatedAcrossGroups() {
        LeagueGroup first = TestSquads.groupOfFour("A", 1, "a1", "a2", "a3", "a4");
        LeagueGroup second = TestSquads.groupOfFour("B", 1, "b1", "b2", "b3", "a1");

        assertThatThrownBy(() -> new League(SEED, List.of(first, second), null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("team names must be unique in the league, repeated: a1");
    }

    @Test
    void leagueRejectsGroupsWithDifferentTeamCounts() {
        LeagueGroup four = TestSquads.groupOfFour("A", 1, "a1", "a2", "a3", "a4");
        SeasonCalendar twoTeamCalendar = new SeasonCalendar(List.of(List.of(new Fixture("b1", "b2")),
                List.of(new Fixture("b2", "b1")), List.of(), List.of(), List.of(), List.of()));
        LeagueGroup two = new LeagueGroup("B", 1, TestSquads.teams("b1", "b2"), twoTeamCalendar);

        assertThatThrownBy(() -> new League(SEED, List.of(four, two), null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("B-1")
                .hasMessageContaining("same number of teams");
    }

    @Test
    void leagueRejectsGroupsWithDifferentRoundCounts() {
        LeagueGroup full = TestSquads.groupOfFour("A", 1, "a1", "a2", "a3", "a4");
        SeasonCalendar shortCalendar = new SeasonCalendar(List.of(
                List.of(new Fixture("b1", "b2"), new Fixture("b3", "b4"))));
        LeagueGroup shortGroup = new LeagueGroup("B", 1, TestSquads.teams("b1", "b2", "b3", "b4"), shortCalendar);

        assertThatThrownBy(() -> new League(SEED, List.of(full, shortGroup), null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("B-1")
                .hasMessageContaining("same number of rounds");
    }

    @Test
    void leagueRejectsACalendarThatNamesAForeignTeam() {
        SeasonCalendar foreign = TestSquads.doubleRoundRobinOfFour("a1", "a2", "a3", "x9");
        LeagueGroup group = new LeagueGroup("A", 1, TestSquads.teams("a1", "a2", "a3", "a4"), foreign);

        assertThatThrownBy(() -> new League(SEED, List.of(group), null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("A-1")
                .hasMessageContaining("x9");
    }

    @Test
    void leagueRejectsACalendarThatLeavesATeamOut() {
        SeasonCalendar partial = new SeasonCalendar(List.of(
                List.of(new Fixture("a1", "a2")), List.of(new Fixture("a2", "a1")),
                List.of(new Fixture("a1", "a3")), List.of(new Fixture("a3", "a1")),
                List.of(new Fixture("a2", "a3")), List.of(new Fixture("a3", "a2"))));
        LeagueGroup group = new LeagueGroup("A", 1, TestSquads.teams("a1", "a2", "a3", "a4"), partial);

        assertThatThrownBy(() -> new League(SEED, List.of(group), null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("A-1");
    }

    @Test
    void leagueAcceptsAUserTeamAmongItsTeams() {
        League league = twoGroupLeague().withUserTeam("b3");

        assertThat(league.userTeam()).contains("b3");
        assertThat(league.userTeamName()).isEqualTo("b3");
    }

    @Test
    void leagueRejectsAUserTeamOutsideItsTeams() {
        LeagueGroup group = TestSquads.groupOfFour("A", 1, "a1", "a2", "a3", "a4");

        assertThatThrownBy(() -> new League(SEED, List.of(group), "nobody"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("user team is not in the league: nobody");
    }

    @Test
    void withUserTeamReturnsANewLeagueAndLeavesTheOriginalUntouched() {
        League original = twoGroupLeague();

        League withUser = original.withUserTeam("a2");

        assertThat(withUser).isNotSameAs(original);
        assertThat(withUser.groups()).isEqualTo(original.groups());
        assertThat(withUser.seed()).isEqualTo(original.seed());
        assertThat(original.userTeam()).isEmpty();
    }

    @Test
    void withUserTeamRejectsUnknownAndNullNames() {
        League league = twoGroupLeague();

        assertThatThrownBy(() -> league.withUserTeam("nobody"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("user team is not in the league: nobody");
        assertThatNullPointerException().isThrownBy(() -> league.withUserTeam(null))
                .withMessage("user team name must not be null");
    }

    @Test
    void teamNamedFindsTheTeamInAnyGroupAndRejectsUnknownNames() {
        League league = twoGroupLeague();

        assertThat(league.teamNamed("b2").name()).isEqualTo("b2");
        assertThatThrownBy(() -> league.teamNamed("nobody"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("unknown team: nobody");
    }

    @Test
    void leaguesWithTheSameContentAreEqual() {
        assertThat(twoGroupLeague()).isEqualTo(twoGroupLeague());
    }

    private League twoGroupLeague() {
        LeagueGroup first = TestSquads.groupOfFour("A", 1, "a1", "a2", "a3", "a4");
        LeagueGroup second = TestSquads.groupOfFour("B", 1, "b1", "b2", "b3", "b4");
        return new League(SEED, List.of(first, second), null);
    }
}
