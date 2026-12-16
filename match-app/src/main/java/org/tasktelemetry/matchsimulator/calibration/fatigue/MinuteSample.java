package org.tasktelemetry.matchsimulator.calibration.fatigue;

import java.util.List;
import java.util.Objects;

public record MinuteSample(List<Double> minutes) {

    public MinuteSample {
        Objects.requireNonNull(minutes, "minutes must not be null");
        minutes = List.copyOf(minutes);
    }

    public static MinuteSample combining(List<MinuteSample> samples) {
        List<Double> allMinutes = samples.stream()
                .flatMap(sample -> sample.minutes().stream())
                .toList();
        return new MinuteSample(allMinutes);
    }

    public int size() {
        return minutes.size();
    }

    public boolean isEmpty() {
        return minutes.isEmpty();
    }

    public double mean() {
        return minutes.stream()
                .mapToDouble(Double::doubleValue)
                .average()
                .orElse(Double.NaN);
    }

    public double min() {
        return minutes.stream()
                .mapToDouble(Double::doubleValue)
                .min()
                .orElse(Double.NaN);
    }

    public double median() {
        if (isEmpty()) {
            return Double.NaN;
        }
        List<Double> sorted = minutes.stream()
                .sorted()
                .toList();
        int upperMiddle = sorted.size() / 2;
        boolean hasSingleMiddle = sorted.size() % 2 == 1;
        if (hasSingleMiddle) {
            return sorted.get(upperMiddle);
        }
        return (sorted.get(upperMiddle - 1) + sorted.get(upperMiddle)) / 2;
    }

    public double standardDeviation() {
        if (isEmpty()) {
            return Double.NaN;
        }
        double mean = mean();
        double sumOfSquaredDeviations = minutes.stream()
                .mapToDouble(minute -> Math.pow(minute - mean, 2))
                .sum();
        double variance = sumOfSquaredDeviations / size();
        return Math.sqrt(variance);
    }
}
