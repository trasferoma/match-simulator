package org.tasktelemetry.matchsimulator.calibration.knockout;

public record KnockoutBenchConfig(int matches, long baseSeed) {

    public KnockoutBenchConfig {
        requireAtLeastOneMatch(matches);
    }

    public static KnockoutBenchConfig defaults() {
        int matches = 4000;
        long baseSeed = 42L;
        return new KnockoutBenchConfig(matches, baseSeed);
    }

    private static void requireAtLeastOneMatch(int matches) {
        if (matches < 1) {
            throw new IllegalArgumentException("matches must be at least 1, was " + matches);
        }
    }
}
