package org.tasktelemetry.matchsimulator.narration.field;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class PitchPointTest {

    @Test
    void theEdgesOfThePitchAreValidPoints() {
        PitchPoint homeCorner = new PitchPoint(0.0, 0.0);
        PitchPoint awayCorner = new PitchPoint(1.0, 1.0);

        assertThat(homeCorner.x()).isEqualTo(0.0);
        assertThat(awayCorner.y()).isEqualTo(1.0);
    }

    @Test
    void aCoordinateOutsideThePitchIsRefusedNamingTheCoordinateAndTheValue() {
        assertThatThrownBy(() -> new PitchPoint(1.01, 0.5))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("x")
                .hasMessageContaining("1.01");
        assertThatThrownBy(() -> new PitchPoint(0.5, -0.1))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("y")
                .hasMessageContaining("-0.1");
    }

    @Test
    void aCoordinateThatIsNotFiniteIsRefused() {
        assertThatThrownBy(() -> new PitchPoint(Double.NaN, 0.5)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new PitchPoint(0.5, Double.POSITIVE_INFINITY))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new PitchPoint(Double.NEGATIVE_INFINITY, 0.5))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void twoPointsWithTheSameCoordinatesAreEqual() {
        assertThat(new PitchPoint(0.25, 0.75)).isEqualTo(new PitchPoint(0.25, 0.75));
    }
}
