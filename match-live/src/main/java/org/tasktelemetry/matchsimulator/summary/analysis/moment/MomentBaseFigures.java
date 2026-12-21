package org.tasktelemetry.matchsimulator.summary.analysis.moment;

public record MomentBaseFigures(double possessionShare, double expectedGoals, double opponentExpectedGoals) {

    public MomentBaseFigures {
        requireShare("possession share", possessionShare);
        requireNotNegativeAndFinite("expected goals", expectedGoals);
        requireNotNegativeAndFinite("opponent expected goals", opponentExpectedGoals);
    }

    private static void requireShare(String name, double value) {
        boolean isShare = value >= 0.0 && value <= 1.0;
        if (!isShare) {
            throw new IllegalArgumentException(name + " must be between 0.0 and 1.0, was " + value);
        }
    }

    private static void requireNotNegativeAndFinite(String name, double value) {
        boolean isNotNegativeAndFinite = value >= 0.0 && Double.isFinite(value);
        if (!isNotNegativeAndFinite) {
            throw new IllegalArgumentException(name + " must not be negative and must be finite, was " + value);
        }
    }
}
