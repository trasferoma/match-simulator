package org.tasktelemetry.matchsimulator.league.management.morale;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class TrainingProfileTest {

    @ParameterizedTest
    @CsvSource({
            "0, 0.98, -20, 1.02, 3",
            "-5, 0.98, -20, 1.02, 3",
            "20, 1.0, -20, 1.02, 3",
            "20, 0.0, -20, 1.02, 3",
            "20, NaN, -20, 1.02, 3",
            "20, 0.98, 0, 1.02, 3",
            "20, 0.98, 5, 1.02, 3",
            "20, 0.98, -20, 1.0, 3",
            "20, 0.98, -20, Infinity, 3",
            "20, 0.98, -20, 1.02, -1"})
    void aProfileWithTheWrongDirectionOrUnusableValuesIsRejected(
            int restMorale, double restFactor, int extraMorale, double extraFactor, int pause) {
        assertThatThrownBy(() -> new TrainingProfile(restMorale, restFactor, extraMorale, extraFactor, pause))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
