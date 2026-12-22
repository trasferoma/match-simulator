package org.tasktelemetry.matchsimulator.league.management.morale;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;

class MoraleProfileTest {

    private static final int FIRST_BAND_NUMBER = 1;
    private static final List<Double> VALID_FACTORS = List.of(
            0.90, 0.91, 0.92, 0.93, 0.94, 0.95, 0.96, 1.0, 1.01, 1.02, 1.03, 1.04, 1.05, 1.06, 1.07);

    @ParameterizedTest
    @CsvSource({"0,1", "66,1", "67,2", "466,7", "467,8", "500,8", "533,8", "534,9", "933,14", "934,15", "1000,15"})
    void aValueFallsInTheBandOfItsFifteenthOfTheScale(int valueTenths, int expectedBandNumber) {
        MoraleProfile profile = MoraleProfile.defaults();

        MoraleBand band = profile.bandOf(valueTenths);

        assertThat(band.ordinal() + FIRST_BAND_NUMBER).isEqualTo(expectedBandNumber);
    }

    @ParameterizedTest
    @CsvSource({"-1", "1001"})
    void aValueOutsideTheScaleIsRejected(int valueTenths) {
        MoraleProfile profile = MoraleProfile.defaults();

        assertThatThrownBy(() -> profile.bandOf(valueTenths))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("within");
    }

    @Test
    void theOpeningValueIsInTheNeutralBandWithFactorOne() {
        MoraleProfile profile = MoraleProfile.defaults();

        assertThat(profile.bandOf(profile.openingTenths())).isEqualTo(MoraleBand.NORMAL);
        assertThat(profile.factorOf(MoraleBand.NORMAL)).isEqualTo(1.0);
    }

    @Test
    void theFactorOfAValueIsTheFactorOfItsBand() {
        MoraleProfile profile = MoraleProfile.defaults();

        assertThat(profile.factorOf(0)).isEqualTo(profile.factorOf(MoraleBand.ROCK_BOTTOM));
        assertThat(profile.factorOf(1000)).isEqualTo(profile.factorOf(MoraleBand.SKY_HIGH));
    }

    @Test
    void validFactorsAreAccepted() {
        MoraleProfile profile = new MoraleProfile(500, 0, 1000, VALID_FACTORS);

        assertThat(profile.bandFactors()).containsExactlyElementsOf(VALID_FACTORS);
    }

    @ParameterizedTest
    @MethodSource("invalidFactorTables")
    void anInvalidFactorTableIsRejected(List<Double> factors) {
        assertThatThrownBy(() -> new MoraleProfile(500, 0, 1000, factors))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("band");
    }

    static List<List<Double>> invalidFactorTables() {
        List<Double> equalNeighbours = List.of(
                0.90, 0.91, 0.92, 0.93, 0.94, 0.95, 0.96, 1.0, 1.0, 1.02, 1.03, 1.04, 1.05, 1.06, 1.07);
        List<Double> descending = List.of(
                0.90, 0.91, 0.92, 0.93, 0.94, 0.95, 0.96, 1.0, 1.01, 1.02, 1.03, 1.04, 1.05, 1.07, 1.06);
        List<Double> neutralBandNotOne = List.of(
                0.90, 0.91, 0.92, 0.93, 0.94, 0.95, 0.96, 1.001, 1.01, 1.02, 1.03, 1.04, 1.05, 1.06, 1.07);
        List<Double> tooFew = VALID_FACTORS.subList(0, 14);
        List<Double> tooMany = List.of(
                0.89, 0.90, 0.91, 0.92, 0.93, 0.94, 0.95, 0.96, 1.0, 1.01, 1.02, 1.03, 1.04, 1.05, 1.06, 1.07);
        return List.of(equalNeighbours, descending, neutralBandNotOne, tooFew, tooMany);
    }
}
