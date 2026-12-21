package org.tasktelemetry.matchsimulator.summary.analysis.moment;

public record MomentThresholds(double notice, double critical) {

    public MomentThresholds {
        requirePositiveAndFinite("notice threshold", notice);
        requirePositiveAndFinite("critical threshold", critical);
        if (notice >= critical) {
            throw new IllegalArgumentException("thresholds must satisfy notice < critical, were " + notice + ", "
                    + critical);
        }
    }

    private static void requirePositiveAndFinite(String name, double value) {
        boolean isPositiveAndFinite = value > 0.0 && Double.isFinite(value);
        if (!isPositiveAndFinite) {
            throw new IllegalArgumentException(name + " must be positive and finite, was " + value);
        }
    }
}
