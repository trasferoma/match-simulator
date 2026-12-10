package org.tasktelemetry.matchsimulator.league.management;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.within;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.coach.squad.CoachAttributes;
import org.tasktelemetry.matchsimulator.coach.squad.CoachProfile;
import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.PlayerAttributes;
import org.tasktelemetry.matchsimulator.engine.team.Role;

class SquadStrengthMeterTest {

    private final SquadStrengthMeter meter = new SquadStrengthMeter();

    @Test
    void strengthIsTheAverageOfTheNineAttributesOfEveryPlayer() {
        PlayerAttributes flat = new PlayerAttributes(40, 40, 40, 40, 40, 40, 40, 40, 40);
        PlayerAttributes ascending = new PlayerAttributes(10, 20, 30, 40, 50, 60, 70, 80, 90);
        Player goalkeeper = new Player("goalkeeper", Role.GOALKEEPER, Player.DEFAULT_AGE, flat);
        Player forward = new Player("forward", Role.FORWARD, Player.DEFAULT_AGE, ascending);
        Squad squad = squad("Alpha", List.of(goalkeeper, forward));

        double strength = meter.strengthOf(squad);

        assertThat(strength).isCloseTo(45.0, within(1e-9));
    }

    @Test
    void strongestFirstOrdersByDecreasingStrength() {
        Squad weak = squadOfRating("Weak", 30);
        Squad strong = squadOfRating("Strong", 70);
        Squad middle = squadOfRating("Middle", 50);

        List<Squad> ordered = meter.strongestFirst(List.of(weak, strong, middle));

        assertThat(ordered).extracting(Squad::name).containsExactly("Strong", "Middle", "Weak");
    }

    @Test
    void strongestFirstBreaksTiesByName() {
        Squad zulu = squadOfRating("Zulu", 50);
        Squad alpha = squadOfRating("Alpha", 50);

        List<Squad> ordered = meter.strongestFirst(List.of(zulu, alpha));

        assertThat(ordered).extracting(Squad::name).containsExactly("Alpha", "Zulu");
    }

    @Test
    void aNullSquadIsRejected() {
        assertThatNullPointerException()
                .isThrownBy(() -> meter.strengthOf(null));
    }

    private Squad squadOfRating(String name, int rating) {
        PlayerAttributes attributes = new PlayerAttributes(rating, rating, rating, rating, rating, rating, rating,
                rating, rating);
        Player goalkeeper = new Player(name + " goalkeeper", Role.GOALKEEPER, Player.DEFAULT_AGE, attributes);
        return squad(name, List.of(goalkeeper));
    }

    private Squad squad(String name, List<Player> players) {
        CoachProfile coach = new CoachProfile(name + " coach", new CoachAttributes(50));
        return new Squad(name, coach, players);
    }
}
