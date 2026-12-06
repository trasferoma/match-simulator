package org.tasktelemetry.matchsimulator.dugout;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.PlayerAttributes;
import org.tasktelemetry.matchsimulator.engine.team.Role;

class StarRaterTest {

    private final StarRater rater = new StarRater();

    @ParameterizedTest
    @CsvSource({"1,1", "20,1", "21,2", "40,2", "41,3", "60,3", "61,4", "80,4", "81,5", "100,5"})
    void theStarsFollowFiveEqualBandsOfTheOneToHundredScale(int value, int expectedStars) {
        Player midfielder = playerWithEveryAttributeAt(Role.MIDFIELDER, value);

        int stars = rater.starsOf(midfielder);

        assertThat(stars).isEqualTo(expectedStars);
    }

    @Test
    void aGoalkeeperIsJudgedOnGoalkeepingPositioningAndAerialAndNotOnShooting() {
        PlayerAttributes attributes = new PlayerAttributes(10, 10, 1, 10, 90, 10, 90, 90, 10);
        Player goalkeeper = new Player("Portiere Prova", Role.GOALKEEPER, attributes);

        int stars = rater.starsOf(goalkeeper);

        assertThat(stars).isEqualTo(5);
    }

    @Test
    void theNaturalRoleDecidesWhichAttributesCountNotTheSectorWhereThePlayerPlays() {
        PlayerAttributes strongInDefence = new PlayerAttributes(10, 10, 10, 90, 90, 90, 90, 10, 10);
        Player defender = new Player("Difensore Prova", Role.DEFENDER, strongInDefence);
        Player forwardWithTheSameAttributes = new Player("Attaccante Prova", Role.FORWARD, strongInDefence);

        int defenderStars = rater.starsOf(defender);
        int forwardStars = rater.starsOf(forwardWithTheSameAttributes);

        assertThat(defenderStars).isEqualTo(5);
        assertThat(forwardStars).isEqualTo(3);
    }

    @Test
    void theAverageIsRoundedToTheNearestIntegerBeforeTheBandIsChosen() {
        PlayerAttributes justAboveTheFirstBand = new PlayerAttributes(1, 20, 21, 1, 20, 21, 1, 1, 1);
        PlayerAttributes justInsideTheFirstBand = new PlayerAttributes(1, 20, 21, 1, 20, 20, 1, 1, 1);
        Player above = new Player("Attaccante Alto", Role.FORWARD, justAboveTheFirstBand);
        Player inside = new Player("Attaccante Basso", Role.FORWARD, justInsideTheFirstBand);

        int starsAbove = rater.starsOf(above);
        int starsInside = rater.starsOf(inside);

        assertThat(starsAbove).isEqualTo(2);
        assertThat(starsInside).isEqualTo(1);
    }

    private Player playerWithEveryAttributeAt(Role role, int value) {
        PlayerAttributes attributes = new PlayerAttributes(value, value, value, value, value, value, value, value,
                value);
        return new Player("Giocatore Prova", role, attributes);
    }
}
