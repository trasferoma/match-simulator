package org.tasktelemetry.matchsimulator.league.management;

public record SurpriseProfile(double minFactor, double maxFactor) {

    public SurpriseProfile {
        requireFinitePositive("surprise minimum factor", minFactor);
        requireFinitePositive("surprise maximum factor", maxFactor);
        requireNeutralFactorReachable(minFactor, maxFactor);
    }

    private static void requireFinitePositive(String name, double value) {
        if (!Double.isFinite(value) || value <= 0) {
            throw new IllegalArgumentException(name + " must be finite and positive, found " + value);
        }
    }

    private static void requireNeutralFactorReachable(double minFactor, double maxFactor) {
        if (minFactor > 1 || maxFactor < 1) {
            throw new IllegalArgumentException("surprise factors must enclose the neutral factor 1, found minimum "
                    + minFactor + " and maximum " + maxFactor);
        }
    }
}
