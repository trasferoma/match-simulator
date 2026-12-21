package org.tasktelemetry.matchsimulator.calibration.analysis;

import java.util.List;
import java.util.Objects;

public final class IndicatorDistribution {

    private static final double MINIMUM_PERCENT = 0.0;
    private static final double MAXIMUM_PERCENT = 100.0;

    private final double[] sortedMagnitudes;

    public IndicatorDistribution(List<Double> gaps) {
        Objects.requireNonNull(gaps, "gaps must not be null");
        this.sortedMagnitudes = gaps.stream()
                .mapToDouble(IndicatorDistribution::finiteMagnitudeOf)
                .sorted()
                .toArray();
    }

    public int size() {
        return sortedMagnitudes.length;
    }

    public double percentile(double percent) {
        requireValidPercent(percent);
        if (sortedMagnitudes.length == 0) {
            return Double.NaN;
        }
        double exactRank = percent * sortedMagnitudes.length / MAXIMUM_PERCENT;
        int ceilingRank = (int) Math.ceil(exactRank);
        int rank = Math.max(1, ceilingRank);
        return sortedMagnitudes[rank - 1];
    }

    public double mean() {
        double sum = 0.0;
        for (double magnitude : sortedMagnitudes) {
            sum += magnitude;
        }
        return sum / sortedMagnitudes.length;
    }

    public double maximum() {
        if (sortedMagnitudes.length == 0) {
            return Double.NaN;
        }
        return sortedMagnitudes[sortedMagnitudes.length - 1];
    }

    public double shareOfZeros() {
        long zeros = 0;
        for (double magnitude : sortedMagnitudes) {
            if (magnitude == 0.0) {
                zeros++;
            }
        }
        return (double) zeros / sortedMagnitudes.length;
    }

    private static double finiteMagnitudeOf(double gap) {
        if (Double.isNaN(gap) || Double.isInfinite(gap)) {
            throw new IllegalArgumentException("a gap must be finite, was " + gap);
        }
        return Math.abs(gap);
    }

    private static void requireValidPercent(double percent) {
        boolean isValid = percent >= MINIMUM_PERCENT && percent <= MAXIMUM_PERCENT;
        if (!isValid) {
            throw new IllegalArgumentException("percent must be between 0 and 100, was " + percent);
        }
    }
}
