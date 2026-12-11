package org.tasktelemetry.matchsimulator.league.management;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.dugout.StarRater;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.PlayerAttributes;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.league.TestSquads;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;
import org.tasktelemetry.matchsimulator.league.model.SeasonCalendar;
import org.tasktelemetry.matchsimulator.league.model.TeamTier;

class DepartmentGraderTest {

    private static final long LEAGUE_SEED = 7L;
    private static final String USER = "Rossi";

    private final DepartmentGrader grader = new DepartmentGrader(new StarRater());

    @Test
    void theWeakestTeamOfTheDivisionGetsTheLowestGradeAndTheStrongestTheHighest() {
        League league = oneGroupLeague(
                uniformTeam(USER, 10), uniformTeam("Verdi", 40), uniformTeam("Blu", 70), uniformTeam("Gialli", 100));

        Map<Role, Integer> weakest = grader.gradesOf(league, USER);
        Map<Role, Integer> strongest = grader.gradesOf(league, "Gialli");

        assertThat(weakest.values()).containsOnly(DepartmentGrader.LOWEST_GRADE);
        assertThat(strongest.values()).containsOnly(DepartmentGrader.HIGHEST_GRADE);
    }

    @Test
    void theTeamsInTheMiddleAreSpacedProportionallyAndRoundedToTheNearestGrade() {
        League league = oneGroupLeague(
                uniformTeam(USER, 10), uniformTeam("Verdi", 40), uniformTeam("Blu", 70), uniformTeam("Gialli", 100));

        Map<Role, Integer> second = grader.gradesOf(league, "Verdi");
        Map<Role, Integer> third = grader.gradesOf(league, "Blu");

        assertThat(second.values()).containsOnly(4);
        assertThat(third.values()).containsOnly(7);
    }

    @Test
    void eachDepartmentIsGradedAgainstTheSameDepartmentOfTheOtherTeams() {
        LeagueTeam user = team(USER, 10, 100, 55, 55);
        LeagueTeam second = team("Verdi", 100, 10, 55, 55);
        LeagueTeam third = team("Blu", 55, 55, 55, 55);
        LeagueTeam fourth = team("Gialli", 55, 55, 55, 55);
        League league = oneGroupLeague(user, second, third, fourth);

        Map<Role, Integer> grades = grader.gradesOf(league, USER);

        assertThat(grades.get(Role.GOALKEEPER)).isEqualTo(1);
        assertThat(grades.get(Role.DEFENDER)).isEqualTo(10);
        assertThat(grades.get(Role.MIDFIELDER)).isEqualTo(5);
        assertThat(grades.get(Role.FORWARD)).isEqualTo(5);
    }

    @Test
    void theDepartmentStrengthIsTheAverageOfAllItsPlayersNotOfTheFirstOne() {
        Player goalkeeper = player("Rossi goalkeeper", Role.GOALKEEPER, 50);
        Player weakDefender = player("Rossi weak defender", Role.DEFENDER, 40);
        Player strongDefender = player("Rossi strong defender", Role.DEFENDER, 60);
        LeagueTeam user = team(USER, goalkeeper, weakDefender, strongDefender);
        League league = oneGroupLeague(user, team("Verdi", 10), team("Blu", 90), team("Gialli", 50));

        Map<Role, Integer> grades = grader.gradesOf(league, USER);

        assertThat(grades.get(Role.DEFENDER)).isEqualTo(6);
    }

    @Test
    void aDivisionWithTwoGroupsComparesTheTeamsOfBothGroupsAndNoOthers() {
        LeagueGroup first = group("A", 1, team(USER, 70), team("a2", 40), team("a3", 40), team("a4", 40));
        LeagueGroup second = group("A", 2, team("b1", 100), team("b2", 40), team("b3", 40), team("b4", 40));
        LeagueGroup otherDivision = group("B", 1, team("c1", 1), team("c2", 40), team("c3", 40), team("c4", 40));
        League league = new League(LEAGUE_SEED, List.of(first, second, otherDivision), USER);

        Map<Role, Integer> grades = grader.gradesOf(league, USER);

        assertThat(grades.get(Role.GOALKEEPER)).isEqualTo(6);
    }

    @Test
    void whenAllTheTeamsHaveTheSameStrengthEveryoneGetsTheMiddleGrade() {
        League league = oneGroupLeague(
                uniformTeam(USER, 50), uniformTeam("Verdi", 50), uniformTeam("Blu", 50), uniformTeam("Gialli", 50));

        Map<Role, Integer> grades = grader.gradesOf(league, USER);

        assertThat(grades.values()).containsOnly(5);
    }

    @Test
    void aDepartmentThatTheTeamDoesNotHaveHasNoGrade() {
        Player goalkeeper = player("Rossi goalkeeper", Role.GOALKEEPER, 50);
        Player defender = player("Rossi defender", Role.DEFENDER, 50);
        LeagueTeam user = team(USER, goalkeeper, defender);
        League league = oneGroupLeague(user, uniformTeam("Verdi", 50), uniformTeam("Blu", 50),
                uniformTeam("Gialli", 50));

        Map<Role, Integer> grades = grader.gradesOf(league, USER);

        assertThat(grades).containsOnlyKeys(Role.GOALKEEPER, Role.DEFENDER);
    }

    @Test
    void teamsWithoutPlayersInADepartmentAreLeftOutOfTheComparison() {
        Player goalkeeper = player("Verdi goalkeeper", Role.GOALKEEPER, 50);
        LeagueTeam withoutForwards = team("Verdi", goalkeeper);
        League league = oneGroupLeague(team(USER, 40), withoutForwards, team("Blu", 40), team("Gialli", 100));

        Map<Role, Integer> grades = grader.gradesOf(league, USER);

        assertThat(grades.get(Role.FORWARD)).isEqualTo(1);
    }

    @Test
    void anUnknownTeamIsRejected() {
        League league = oneGroupLeague(team(USER, 50), team("Verdi", 50), team("Blu", 50), team("Gialli", 50));

        assertThatIllegalArgumentException()
                .isThrownBy(() -> grader.gradesOf(league, "Nessuno"))
                .withMessageContaining("Nessuno");
    }

    @Test
    void missingCollaboratorsAreRejected() {
        League league = oneGroupLeague(team(USER, 50), team("Verdi", 50), team("Blu", 50), team("Gialli", 50));

        assertThatNullPointerException().isThrownBy(() -> new DepartmentGrader(null));
        assertThatNullPointerException().isThrownBy(() -> grader.gradesOf(null, USER));
        assertThatNullPointerException().isThrownBy(() -> grader.gradesOf(league, null));
    }

    private static League oneGroupLeague(LeagueTeam first, LeagueTeam second, LeagueTeam third, LeagueTeam fourth) {
        LeagueGroup group = group("A", 1, first, second, third, fourth);
        return new League(LEAGUE_SEED, List.of(group), USER);
    }

    private static LeagueGroup group(
            String division, int index, LeagueTeam first, LeagueTeam second, LeagueTeam third, LeagueTeam fourth) {
        SeasonCalendar calendar = TestSquads.doubleRoundRobinOfFour(
                first.name(), second.name(), third.name(), fourth.name());
        return new LeagueGroup(division, index, List.of(first, second, third, fourth), calendar);
    }

    private static LeagueTeam uniformTeam(String name, int strength) {
        return team(name, strength, strength, strength, strength);
    }

    private static LeagueTeam team(String name, int goalkeeper) {
        return team(name, goalkeeper, goalkeeper, goalkeeper, goalkeeper);
    }

    private static LeagueTeam team(String name, int goalkeeper, int defender, int midfielder, int forward) {
        Player keeper = player(name + " goalkeeper", Role.GOALKEEPER, goalkeeper);
        Player back = player(name + " defender", Role.DEFENDER, defender);
        Player middle = player(name + " midfielder", Role.MIDFIELDER, midfielder);
        Player front = player(name + " forward", Role.FORWARD, forward);
        return team(name, keeper, back, middle, front);
    }

    private static LeagueTeam team(String name, Player... players) {
        Squad plainSquad = TestSquads.squad(name);
        Squad squad = new Squad(name, plainSquad.coach(), List.of(players));
        return new LeagueTeam(squad, TeamTier.MEDIUM);
    }

    private static Player player(String name, Role role, int strength) {
        PlayerAttributes attributes = new PlayerAttributes(strength, strength, strength, strength, strength, strength,
                strength, strength, strength);
        return new Player(name, role, Player.DEFAULT_AGE, attributes);
    }
}
