package org.tasktelemetry.matchsimulator.calibration.analysis;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.engine.team.PlayStyle;

class StyleMatrixMeasurementTest {

    private static final StylePair BALANCED_ATTACKING = new StylePair(PlayStyle.BALANCED, PlayStyle.ATTACKING);
    private static final StylePair BALANCED_DEFENSIVE = new StylePair(PlayStyle.BALANCED, PlayStyle.DEFENSIVE);
    private static final List<Double> NO_ADVANTAGE = List.of(0.0, 0.0);

    @Test
    void theAdvantageOfAPairIsTheMeanOfItsSamplesAndTheMirrorCellIsTheOpposite() {
        StyleMatrixMeasurement measurement = measurementWith(BALANCED_ATTACKING, List.of(1.0, 3.0));

        assertThat(measurement.advantageOf(PlayStyle.BALANCED, PlayStyle.ATTACKING)).isEqualTo(2.0);
        assertThat(measurement.advantageOf(PlayStyle.ATTACKING, PlayStyle.BALANCED)).isEqualTo(-2.0);
        assertThat(measurement.advantageOf(PlayStyle.ATTACKING, PlayStyle.ATTACKING)).isZero();
    }

    @Test
    void theStandardErrorIsTheSampleDeviationOverTheRootOfTheSampleCountForBothCellsOfThePair() {
        StyleMatrixMeasurement measurement = measurementWith(BALANCED_ATTACKING, List.of(0.0, 0.0, 2.0, 2.0));
        double expected = Math.sqrt(1.0 / 3.0);

        assertThat(measurement.standardErrorOf(PlayStyle.BALANCED, PlayStyle.ATTACKING))
                .isCloseTo(expected, within(1e-12));
        assertThat(measurement.standardErrorOf(PlayStyle.ATTACKING, PlayStyle.BALANCED))
                .isCloseTo(expected, within(1e-12));
        assertThat(measurement.standardErrorOf(PlayStyle.BALANCED, PlayStyle.BALANCED)).isZero();
    }

    @Test
    void theProposedNoiseMarginIsTwiceTheLargestStandardErrorOfAnyPair() {
        Map<StylePair, List<Double>> samples = noAdvantageEverywhere();
        samples.put(BALANCED_ATTACKING, List.of(1.0, 3.0));
        samples.put(BALANCED_DEFENSIVE, List.of(0.0, 0.5));
        StyleMatrixMeasurement measurement = new StyleMatrixMeasurement(samples);

        assertThat(measurement.largestStandardError()).isEqualTo(1.0);
        assertThat(measurement.proposedNoiseMargin()).isEqualTo(2.0);
    }

    @Test
    void aMeasurementMissingAPairIsRejected() {
        Map<StylePair, List<Double>> samples = noAdvantageEverywhere();
        samples.remove(BALANCED_DEFENSIVE);

        assertThatThrownBy(() -> new StyleMatrixMeasurement(samples))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("missing samples for the style pair");
    }

    @Test
    void aPairWithASingleSampleIsRejectedBecauseItsErrorCannotBeMeasured() {
        Map<StylePair, List<Double>> samples = noAdvantageEverywhere();
        samples.put(BALANCED_ATTACKING, List.of(1.0));

        assertThatThrownBy(() -> new StyleMatrixMeasurement(samples))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("needs at least 2 samples");
    }

    private StyleMatrixMeasurement measurementWith(StylePair pair, List<Double> samplesOfPair) {
        Map<StylePair, List<Double>> samples = noAdvantageEverywhere();
        samples.put(pair, samplesOfPair);
        return new StyleMatrixMeasurement(samples);
    }

    private Map<StylePair, List<Double>> noAdvantageEverywhere() {
        Map<StylePair, List<Double>> samples = new HashMap<>();
        for (StylePair pair : StylePair.all()) {
            samples.put(pair, NO_ADVANTAGE);
        }
        return samples;
    }
}
