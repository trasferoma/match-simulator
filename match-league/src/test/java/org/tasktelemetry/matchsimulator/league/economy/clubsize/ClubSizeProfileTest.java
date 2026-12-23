package org.tasktelemetry.matchsimulator.league.economy.clubsize;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ClubSizeProfileTest {

    @Test
    void theDefaultsAreTheCalibratedValues() {
        ClubSizeProfile expected = new ClubSizeProfile(3, new ClubSizeStepThresholds(4, 3),
                new ClubSizeStepThresholds(11, 3), 2, 3);

        assertThat(ClubSizeProfile.defaults()).isEqualTo(expected);
    }

    @ParameterizedTest
    @CsvSource({"0,1,1,1,1,1,1", "1,0,1,1,1,1,1", "1,1,0,1,1,1,1", "1,1,1,0,1,1,1", "1,1,1,1,0,1,1",
            "1,1,1,1,1,0,1", "1,1,1,1,1,1,0", "1,1,1,1,1,1,-1"})
    void aThresholdBelowOneIsRejected(int margin, int smallGrowth, int smallDescent, int largeGrowth,
            int largeDescent, int belowSeasons, int lowestSeasons) {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> profileOf(margin, smallGrowth, smallDescent, largeGrowth, largeDescent,
                        belowSeasons, lowestSeasons))
                .withMessageContaining("at least 1");
    }

    private static ClubSizeProfile profileOf(int margin, int smallGrowth, int smallDescent, int largeGrowth,
            int largeDescent, int belowSeasons, int lowestSeasons) {
        ClubSizeStepThresholds smallMedium = new ClubSizeStepThresholds(smallGrowth, smallDescent);
        ClubSizeStepThresholds mediumLarge = new ClubSizeStepThresholds(largeGrowth, largeDescent);
        return new ClubSizeProfile(margin, smallMedium, mediumLarge, belowSeasons, lowestSeasons);
    }

    @ParameterizedTest
    @CsvSource({"-1,5,2,false,false", "0,0,2,false,false", "5,5,-1,false,false", "5,5,2,true,true"})
    void anInvalidSeasonOutcomeIsRejected(int expected, int finalPosition, int promotionPlaces, boolean promoted,
            boolean stayedInLowestSeries) {
        assertThatIllegalArgumentException().isThrownBy(() -> new ClubSeasonOutcome(expected, finalPosition,
                promotionPlaces, promoted, stayedInLowestSeries));
    }

    @Test
    void aSeasonOutcomeWithoutExpectationSaysSo() {
        ClubSeasonOutcome outcome = ClubSeasonOutcome.withoutExpectation(4, 2, false, false);

        assertThat(outcome.hasExpectation()).isFalse();
        assertThat(outcome.expectedPosition()).isEqualTo(ClubSeasonOutcome.NO_EXPECTATION);
    }
}
