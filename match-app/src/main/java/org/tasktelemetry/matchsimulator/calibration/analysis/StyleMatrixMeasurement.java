package org.tasktelemetry.matchsimulator.calibration.analysis;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.engine.team.PlayStyle;

final class StyleMatrixMeasurement {

    private static final double NOISE_MARGIN_IN_STANDARD_ERRORS = 2.0;
    private static final int MINIMUM_SAMPLES = 2;

    private final Map<StylePair, List<Double>> advantageSamples;

    StyleMatrixMeasurement(Map<StylePair, List<Double>> advantageSamples) {
        Objects.requireNonNull(advantageSamples, "advantage samples must not be null");
        Map<StylePair, List<Double>> copy = new LinkedHashMap<>();
        for (StylePair pair : StylePair.all()) {
            List<Double> samples = advantageSamples.get(pair);
            requireEnoughSamples(pair, samples);
            List<Double> samplesCopy = List.copyOf(samples);
            copy.put(pair, samplesCopy);
        }
        this.advantageSamples = copy;
    }

    double advantageOf(PlayStyle first, PlayStyle against) {
        if (first == against) {
            return 0.0;
        }
        StylePair pair = StylePair.of(first, against);
        List<Double> samples = advantageSamples.get(pair);
        double mean = meanOf(samples);
        if (pair.first() == first) {
            return mean;
        }
        return -mean;
    }

    double standardErrorOf(PlayStyle first, PlayStyle against) {
        if (first == against) {
            return 0.0;
        }
        StylePair pair = StylePair.of(first, against);
        List<Double> samples = advantageSamples.get(pair);
        return standardErrorOfSamples(samples);
    }

    double largestStandardError() {
        return advantageSamples.values().stream()
                .mapToDouble(StyleMatrixMeasurement::standardErrorOfSamples)
                .max()
                .orElseThrow();
    }

    double proposedNoiseMargin() {
        double largestStandardError = largestStandardError();
        return NOISE_MARGIN_IN_STANDARD_ERRORS * largestStandardError;
    }

    static double noiseMarginInStandardErrors() {
        return NOISE_MARGIN_IN_STANDARD_ERRORS;
    }

    private static void requireEnoughSamples(StylePair pair, List<Double> samples) {
        if (samples == null) {
            throw new IllegalArgumentException("missing samples for the style pair " + pair);
        }
        if (samples.size() < MINIMUM_SAMPLES) {
            throw new IllegalArgumentException("the style pair " + pair + " needs at least " + MINIMUM_SAMPLES
                    + " samples, had " + samples.size());
        }
    }

    private static double meanOf(List<Double> samples) {
        double sum = 0.0;
        for (double sample : samples) {
            sum += sample;
        }
        return sum / samples.size();
    }

    private static double standardErrorOfSamples(List<Double> samples) {
        double mean = meanOf(samples);
        double squaredDeviations = 0.0;
        for (double sample : samples) {
            double deviation = sample - mean;
            squaredDeviations += deviation * deviation;
        }
        double variance = squaredDeviations / (samples.size() - 1);
        return Math.sqrt(variance / samples.size());
    }
}
