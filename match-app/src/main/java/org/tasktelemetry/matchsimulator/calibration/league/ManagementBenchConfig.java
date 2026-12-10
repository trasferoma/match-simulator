package org.tasktelemetry.matchsimulator.calibration.league;

import java.util.List;
import java.util.Objects;

public record ManagementBenchConfig(int seasonsPerChain, List<Long> seeds) {

    public ManagementBenchConfig {
        Objects.requireNonNull(seeds, "seeds must not be null");
        seeds = List.copyOf(seeds);
        requireAtLeastOneSeason(seasonsPerChain);
        requireAtLeastOneSeed(seeds);
    }

    public static ManagementBenchConfig defaults() {
        int seasonsPerChain = 5;
        long bundledSeed = 20261206L;
        long timingSeed = 20261208L;
        List<Long> seeds = List.of(bundledSeed, timingSeed);
        return new ManagementBenchConfig(seasonsPerChain, seeds);
    }

    private static void requireAtLeastOneSeason(int seasonsPerChain) {
        if (seasonsPerChain < 1) {
            throw new IllegalArgumentException("seasons per chain must be at least 1, was " + seasonsPerChain);
        }
    }

    private static void requireAtLeastOneSeed(List<Long> seeds) {
        if (seeds.isEmpty()) {
            throw new IllegalArgumentException("at least one seed is needed");
        }
    }
}
