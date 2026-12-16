package org.tasktelemetry.matchsimulator.calibration.fatigue;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

class MinuteSampleTest {

    private final MinuteSample sample = new MinuteSample(List.of(2.0, 4.0, 4.0, 4.0, 5.0, 5.0, 7.0, 9.0));

    @Test
    void theMedianOfAnEvenSizedSampleIsTheMeanOfTheTwoMiddleValues() {
        assertThat(sample.median()).isEqualTo(4.5);
    }

    @Test
    void theStandardDeviationIsTheOneOfTheWholePopulation() {
        assertThat(sample.standardDeviation()).isEqualTo(2.0);
    }
}
