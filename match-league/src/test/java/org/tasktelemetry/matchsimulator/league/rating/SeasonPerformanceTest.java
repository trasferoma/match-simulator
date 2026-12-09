package org.tasktelemetry.matchsimulator.league.rating;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class SeasonPerformanceTest {

    @Test
    void theAverageIsTheSumWeightedOnMinutesRoundedHalfUp() {
        SeasonPerformance exact = new SeasonPerformance(1, 90, 90 * 63);
        SeasonPerformance halfway = new SeasonPerformance(2, 120, 5400 + 2700);
        SeasonPerformance justBelowHalf = new SeasonPerformance(1, 100, 100 * 60 + 49);

        assertThat(exact.averageTenths()).isEqualTo(63);
        assertThat(halfway.averageTenths()).isEqualTo(68);
        assertThat(justBelowHalf.averageTenths()).isEqualTo(60);
    }

    @Test
    void plusAddsMatchesMinutesAndRatingMinutes() {
        SeasonPerformance first = new SeasonPerformance(1, 90, 5400);
        SeasonPerformance second = new SeasonPerformance(1, 30, 2700);

        SeasonPerformance total = first.plus(second);

        assertThat(total).isEqualTo(new SeasonPerformance(2, 120, 8100));
    }

    @Test
    void noMatchOrNoMinutesIsRejected() {
        assertThatThrownBy(() -> new SeasonPerformance(0, 90, 5400))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("performance matches must be at least 1, was 0");
        assertThatThrownBy(() -> new SeasonPerformance(1, 0, 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("performance minutes must be positive, was 0");
        assertThatThrownBy(() -> new SeasonPerformance(1, -90, 5400))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("performance minutes must be positive, was -90");
    }

    @Test
    void aSumOfRatingsOutsideTheScaleOfTheMinutesIsRejected() {
        assertThatThrownBy(() -> new SeasonPerformance(1, 90, 90 * 30 - 1))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("performance rating-minutes sum must be between 2700 and 9000 for 90 minutes, was 2699");
        assertThatThrownBy(() -> new SeasonPerformance(1, 90, 90 * 100 + 1))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("performance rating-minutes sum must be between 2700 and 9000 for 90 minutes, was 9001");
    }

    @Test
    void theLimitsOfTheScaleAreAccepted() {
        SeasonPerformance lowest = new SeasonPerformance(1, 90, 90 * 30);
        SeasonPerformance highest = new SeasonPerformance(1, 90, 90 * 100);

        assertThat(lowest.averageTenths()).isEqualTo(30);
        assertThat(highest.averageTenths()).isEqualTo(100);
    }
}
