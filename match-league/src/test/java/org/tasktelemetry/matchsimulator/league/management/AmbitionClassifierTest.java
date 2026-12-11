package org.tasktelemetry.matchsimulator.league.management;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.coach.squad.CoachAttributes;
import org.tasktelemetry.matchsimulator.coach.squad.CoachProfile;
import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.PlayerAttributes;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.league.TestSquads;
import org.tasktelemetry.matchsimulator.league.model.Ambition;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;
import org.tasktelemetry.matchsimulator.league.model.SeasonCalendar;
import org.tasktelemetry.matchsimulator.league.model.TeamTier;

class AmbitionClassifierTest {

    private final AmbitionClassifier classifier = AmbitionClassifier.standard();

    @Test
    void theAmbitionFollowsTheExpectedPositionInTheGroupAndNotTheTier() {
        League league = leagueOf(groupOfRatings("A", 1, 71, 70, 60, 50));

        assertThat(classifier.ambitionOf(league, "A-1-71")).isEqualTo(Ambition.TITLE);
        assertThat(classifier.ambitionOf(league, "A-1-70")).isEqualTo(Ambition.MID_TABLE);
        assertThat(classifier.ambitionOf(league, "A-1-60")).isEqualTo(Ambition.MID_TABLE);
        assertThat(classifier.ambitionOf(league, "A-1-50")).isEqualTo(Ambition.SURVIVAL);
    }

    @Test
    void theExpectedPositionIsTheOneOfTheGroupOfTheTeam() {
        LeagueGroup top = groupOfRatings("A", 1, 90, 85, 80, 75);
        LeagueGroup bottom = groupOfRatings("B", 1, 30, 25, 20, 15);
        League league = leagueOf(top, bottom);

        assertThat(classifier.ambitionOf(league, "B-1-30")).isEqualTo(Ambition.TITLE);
        assertThat(classifier.ambitionOf(league, "A-1-75")).isEqualTo(Ambition.SURVIVAL);
    }

    @Test
    void anUnknownTeamIsRejected() {
        League league = leagueOf(groupOfRatings("A", 1, 70, 60, 50, 40));

        assertThatIllegalArgumentException().isThrownBy(() -> classifier.ambitionOf(league, "Nobody"))
                .withMessageContaining("Nobody");
    }

    @Test
    void missingArgumentsAreRejected() {
        League league = leagueOf(groupOfRatings("A", 1, 70, 60, 50, 40));

        assertThatNullPointerException().isThrownBy(() -> classifier.ambitionOf(null, "A-1-70"));
        assertThatNullPointerException().isThrownBy(() -> classifier.ambitionOf(league, null));
    }

    private League leagueOf(LeagueGroup... groups) {
        return new League(1L, List.of(groups), null);
    }

    private LeagueGroup groupOfRatings(String division, int index, int first, int second, int third, int fourth) {
        String prefix = division + "-" + index + "-";
        Squad a = squadOfRating(prefix + first, first);
        Squad b = squadOfRating(prefix + second, second);
        Squad c = squadOfRating(prefix + third, third);
        Squad d = squadOfRating(prefix + fourth, fourth);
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
