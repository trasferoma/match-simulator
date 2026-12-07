package org.tasktelemetry.matchsimulator.dugout;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.engine.team.PlayerAttributes;

class StarScaleTest {

    @ParameterizedTest
    @CsvSource({"1,1", "20,1", "21,2", "40,2", "41,3", "60,3", "61,4", "80,4", "81,5", "100,5"})
    void theFullRangeKeepsFiveBandsOfTwentyPoints(double rating, int expectedStars) {
        StarScale fullRange = StarScale.fullRange();

        int stars = fullRange.starsFor(rating);

        assertThat(stars).isEqualTo(expectedStars);
    }

    @ParameterizedTest
    @CsvSource({"1,1", "40,1", "41,1", "50,2", "60,3", "70,4", "80,5", "100,5"})
    void aWindowSpreadsTheFiveStarsBetweenTheFloorAndTheThreshold(double rating, int expectedStars) {
        StarScale window = new StarScale(40, 80);

        int stars = window.starsFor(rating);

        assertThat(stars).isEqualTo(expectedStars);
    }

    @ParameterizedTest
    @CsvSource({"40.4,1", "40.5,1", "50.4,2", "49.4,1", "49.5,2"})
    void theRatingIsRoundedToTheNearestIntegerBeforeTheBandIsChosen(double rating, int expectedStars) {
        StarScale window = new StarScale(40, 80);

        int stars = window.starsFor(rating);

        assertThat(stars).isEqualTo(expectedStars);
    }

    @Test
    void theNarrowestWindowGivesOneStarPerPoint() {
        StarScale narrowest = new StarScale(10, 14);

        assertThat(narrowest.starsFor(10)).isEqualTo(1);
        assertThat(narrowest.starsFor(11)).isEqualTo(2);
        assertThat(narrowest.starsFor(12)).isEqualTo(3);
        assertThat(narrowest.starsFor(13)).isEqualTo(4);
        assertThat(narrowest.starsFor(14)).isEqualTo(5);
    }

    @Test
    void aFloorBelowTheMinimumIsRejectedNamingTheValue() {
        assertThatThrownBy(() -> new StarScale(PlayerAttributes.MIN_VALUE - 1, 50))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining(String.valueOf(PlayerAttributes.MIN_VALUE - 1));
    }

    @Test
    void aThresholdAboveTheMaximumIsRejectedNamingTheValue() {
        assertThatThrownBy(() -> new StarScale(1, PlayerAttributes.MAX_VALUE + 1))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining(String.valueOf(PlayerAttributes.MAX_VALUE + 1));
    }

    @Test
    void aWindowTooNarrowForFiveStarsIsRejectedNamingTheValues() {
        assertThatThrownBy(() -> new StarScale(10, 13))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("13")
                .hasMessageContaining("10");
    }
}
