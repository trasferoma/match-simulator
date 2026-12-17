package org.tasktelemetry.matchsimulator.summary.analysis;

public record BaseFigures(int homeShots, int awayShots, double homeExpectedGoals, double awayExpectedGoals,
        double homePossessionShare) {

    public BaseFigures {
        requireNotNegative("home shots", homeShots);
        requireNotNegative("away shots", awayShots);
        requireNotNegativeAndFinite("home expected goals", homeExpectedGoals);
        requireNotNegativeAndFinite("away expected goals", awayExpectedGoals);
        requireShare("home possession share", homePossessionShare);
    }

    private static void requireNotNegative(String name, int value) {
        if (value < 0) {
            throw new IllegalArgumentException(name + " must not be negative, was " + value);
        }
    }

    private static void requireNotNegativeAndFinite(String name, double value) {
        boolean isNotNegativeAndFinite = value >= 0.0 && !Double.isInfinite(value);
        if (!isNotNegativeAndFinite) {
            throw new IllegalArgumentException(name + " must not be negative and must be finite, was " + value);
        }
    }

    private static void requireShare(String name, double value) {
        boolean isShare = value >= 0.0 && value <= 1.0;
        if (!isShare) {
            throw new IllegalArgumentException(name + " must be between 0.0 and 1.0, was " + value);
        }
    }
}
