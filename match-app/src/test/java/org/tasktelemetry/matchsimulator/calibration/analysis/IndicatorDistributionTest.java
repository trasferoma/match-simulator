package org.tasktelemetry.matchsimulator.calibration.analysis;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class IndicatorDistributionTest {

    private static final List<Double> TEN_SIGNED_GAPS = List.of(-1.0, 2.0, -3.0, 4.0, -5.0, 6.0, -7.0, 8.0, -9.0,
            10.0);

    @ParameterizedTest
    @CsvSource({"0, 1", "10, 1", "50, 5", "90, 9", "95, 10", "99, 10", "100, 10"})
    void aPercentileIsTheValueAtTheNearestRankOfTheSortedMagnitudes(double percent, double expected) {
        IndicatorDistribution distribution = new IndicatorDistribution(TEN_SIGNED_GAPS);

        assertThat(distribution.percentile(percent)).isEqualTo(expected);
    }

    @ParameterizedTest
    @ValueSource(doubles = {0.0, 50.0, 100.0})
    void aSingleSampleIsEveryPercentile(double percent) {
        IndicatorDistribution distribution = new IndicatorDistribution(List.of(-3.0));

        assertThat(distribution.percentile(percent)).isEqualTo(3.0);
    }

    @Test
    void tiedValuesMakeTheLowerPercentilesEqualAndLeaveTheStepToTheTail() {
        List<Double> nineTiedAndOneLarger = List.of(2.0, -2.0, 2.0, -2.0, 2.0, -2.0, 2.0, -2.0, 2.0, 10.0);
        IndicatorDistribution distribution = new IndicatorDistribution(nineTiedAndOneLarger);

        assertThat(distribution.percentile(90.0)).isEqualTo(2.0);
        assertThat(distribution.percentile(95.0)).isEqualTo(10.0);
    }

    @ParameterizedTest
    @ValueSource(doubles = {-0.5, 100.5})
    void aPercentOutsideZeroToOneHundredIsRejected(double percent) {
        IndicatorDistribution distribution = new IndicatorDistribution(TEN_SIGNED_GAPS);

        assertThatThrownBy(() -> distribution.percentile(percent))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("percent must be between 0 and 100");
    }
}
