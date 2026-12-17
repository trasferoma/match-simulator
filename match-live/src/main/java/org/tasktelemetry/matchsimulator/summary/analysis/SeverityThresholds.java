package org.tasktelemetry.matchsimulator.summary.analysis;

public record SeverityThresholds(double moderate, double strong, double extreme) {

    public SeverityThresholds {
        requirePositiveAndFinite("moderate threshold", moderate);
        requirePositiveAndFinite("strong threshold", strong);
        requirePositiveAndFinite("extreme threshold", extreme);
        requireIncreasing(moderate, strong, extreme);
    }

    private static void requirePositiveAndFinite(String name, double value) {
        boolean isPositiveAndFinite = value > 0.0 && !Double.isInfinite(value);
        if (!isPositiveAndFinite) {
            throw new IllegalArgumentException(name + " must be positive and finite, was " + value);
        }
    }

    private static void requireIncreasing(double moderate, double strong, double extreme) {
        boolean isIncreasing = moderate < strong && strong < extreme;
        if (!isIncreasing) {
            throw new IllegalArgumentException("thresholds must satisfy moderate < strong < extreme, were "
                    + moderate + ", " + strong + ", " + extreme);
        }
    }
}
