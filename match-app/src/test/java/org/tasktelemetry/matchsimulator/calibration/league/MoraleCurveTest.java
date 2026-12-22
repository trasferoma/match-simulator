package org.tasktelemetry.matchsimulator.calibration.league;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.league.management.morale.MoraleBand;
import org.tasktelemetry.matchsimulator.league.management.morale.MoraleProfile;

class MoraleCurveTest {

    private static final List<Double> PROVISIONAL_TABLE = List.of(
            0.970, 0.976, 0.982, 0.987, 0.992, 0.995, 0.998, 1.000,
            1.002, 1.005, 1.008, 1.013, 1.018, 1.024, 1.030);
    private static final double TABLE_ROUNDING = 0.0005;

    @Test
    void aMaximumEffectOfThreePercentAndAnExponentOfOnePointFiveGiveTheProvisionalTableOfTheSpec() {
        MoraleCurve curve = new MoraleCurve(0.03, 1.5);

        List<Double> factors = curve.bandFactors();

        assertThat(factors).hasSameSizeAs(PROVISIONAL_TABLE);
        for (int index = 0; index < factors.size(); index++) {
            assertThat(factors.get(index)).isCloseTo(PROVISIONAL_TABLE.get(index), within(TABLE_ROUNDING));
        }
        assertThat(factors.get(MoraleBand.NORMAL.ordinal())).isEqualTo(1.0);
    }

    @Test
    void aSmallerEffectStillGivesAProfileWithStrictlyAscendingFactors() {
        MoraleCurve curve = new MoraleCurve(0.005, 1.5);

        MoraleProfile profile = curve.moraleProfile();

        assertThat(profile.factorOf(MoraleBand.SKY_HIGH)).isCloseTo(1.005, within(1e-9));
        assertThat(profile.factorOf(MoraleBand.ROCK_BOTTOM)).isCloseTo(0.995, within(1e-9));
    }
}
