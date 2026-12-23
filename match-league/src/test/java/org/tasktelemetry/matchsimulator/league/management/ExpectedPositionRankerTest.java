package org.tasktelemetry.matchsimulator.league.management;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.entry;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.coach.squad.CoachAttributes;
import org.tasktelemetry.matchsimulator.coach.squad.CoachProfile;
import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.PlayerAttributes;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.league.TestSquads;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;
import org.tasktelemetry.matchsimulator.league.model.SeasonCalendar;
import org.tasktelemetry.matchsimulator.league.model.TeamTier;

class ExpectedPositionRankerTest {

    private final ExpectedPositionRanker ranker = ExpectedPositionRanker.standard();

    @Test
    void theStrongestTeamIsFirstAndTheWeakestIsLast() {
        League league = leagueOf(groupOfRatings("A", 1, 70, 60, 50, 40));

        assertThat(ranker.expectedPositionOf(league, "A-1-70")).isEqualTo(1);
        assertThat(ranker.expectedPositionOf(league, "A-1-60")).isEqualTo(2);
        assertThat(ranker.expectedPositionOf(league, "A-1-40")).isEqualTo(4);
    }

    @Test
    void teamsWithTheSameStrengthAreOrderedByName() {
        LeagueGroup group = groupOf("A", 1, squadOfRating("Delta", 50), squadOfRating("Bravo", 50),
                squadOfRating("Charlie", 50), squadOfRating("Alpha", 50));
        League league = leagueOf(group);

        assertThat(ranker.expectedPositionOf(league, "Alpha")).isEqualTo(1);
        assertThat(ranker.expectedPositionOf(league, "Bravo")).isEqualTo(2);
        assertThat(ranker.expectedPositionOf(league, "Charlie")).isEqualTo(3);
        assertThat(ranker.expectedPositionOf(league, "Delta")).isEqualTo(4);
    }

    @Test
    void theSameQuestionGivesTheSameAnswer() {
        League league = leagueOf(groupOfRatings("A", 1, 70, 60, 50, 40));

        int first = ranker.expectedPositionOf(league, "A-1-50");
        int second = ranker.expectedPositionOf(league, "A-1-50");

        assertThat(second).isEqualTo(first);
    }

    @Test
    void anUnknownTeamIsRejected() {
        League league = leagueOf(groupOfRatings("A", 1, 70, 60, 50, 40));

        assertThatIllegalArgumentException()
                .isThrownBy(() -> ranker.expectedPositionOf(league, "Nobody"))
                .withMessageContaining("Nobody");
    }

    @Test
    void thePositionIsCountedInsideTheGroupOfTheTeamInALeagueWithThreeSeries() {
        LeagueGroup top = groupOfRatings("A", 1, 90, 85, 80, 75);
        LeagueGroup middle = groupOfRatings("B", 1, 60, 55, 50, 45);
        LeagueGroup bottom = groupOfRatings("C", 1, 30, 25, 20, 15);
        League league = leagueOf(top, middle, bottom);

        assertThat(ranker.expectedPositionOf(league, "B-1-60")).isEqualTo(1);
        assertThat(ranker.expectedPositionOf(league, "B-1-45")).isEqualTo(4);
        assertThat(ranker.expectedPositionOf(league, "C-1-30")).isEqualTo(1);
        assertThat(ranker.expectedPositionOf(league, "A-1-75")).isEqualTo(4);
    }

    @Test
    void theExpectedPositionsOfTheLeagueGiveEveryTeamItsOwnPositionInItsGroup() {
        LeagueGroup top = groupOfRatings("A", 1, 90, 85, 80, 75);
        LeagueGroup bottom = groupOfRatings("C", 1, 30, 25, 20, 15);
        League league = leagueOf(top, bottom);

        ExpectedPositions positions = ranker.expectedPositionsOf(league);

        assertThat(positions.positionByTeam()).containsExactly(
                entry("A-1-90", 1), entry("A-1-85", 2), entry("A-1-80", 3), entry("A-1-75", 4),
                entry("C-1-30", 1), entry("C-1-25", 2), entry("C-1-20", 3), entry("C-1-15", 4));
        assertThat(positions.positionOf("C-1-20")).hasValue(ranker.expectedPositionOf(league, "C-1-20"));
    }

    private League leagueOf(LeagueGroup... groups) {
        return new League(1L, List.of(groups), null);
    }

    private LeagueGroup groupOfRatings(String division, int index, int first, int second, int third, int fourth) {
        String prefix = division + "-" + index + "-";
        return groupOf(division, index, squadOfRating(prefix + first, first), squadOfRating(prefix + second, second),
                squadOfRating(prefix + third, third), squadOfRating(prefix + fourth, fourth));
    }

    private LeagueGroup groupOf(String division, int index, Squad a, Squad b, Squad c, Squad d) {
        List<LeagueTeam> teams = List.of(a, b, c, d).stream()
                .map(squad -> new LeagueTeam(squad, TeamTier.MEDIUM))
                .toList();
        SeasonCalendar calendar = TestSquads.doubleRoundRobinOfFour(a.name(), b.name(), c.name(), d.name());
        return new LeagueGroup(division, index, teams, calendar);
    }

    private Squad squadOfRating(String name, int rating) {
        PlayerAttributes attributes = new PlayerAttributes(rating, rating, rating, rating, rating, rating, rating,
                rating, rating);
        Player goalkeeper = new Player(name + " goalkeeper", Role.GOALKEEPER, Player.DEFAULT_AGE, attributes);
        CoachProfile coach = new CoachProfile(name + " coach", new CoachAttributes(50));
        return new Squad(name, coach, List.of(goalkeeper));
    }
}
