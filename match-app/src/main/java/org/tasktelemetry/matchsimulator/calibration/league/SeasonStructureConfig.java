package org.tasktelemetry.matchsimulator.calibration.league;

import java.util.List;
import java.util.Objects;

public record SeasonStructureConfig(int seasonsPerChain, List<Long> seeds) {

    public SeasonStructureConfig {
        Objects.requireNonNull(seeds, "seeds must not be null");
        seeds = List.copyOf(seeds);
        requireAtLeastOneSeason(seasonsPerChain);
        requireAtLeastOneSeed(seeds);
    }

    public static SeasonStructureConfig defaults() {
        int seasonsPerChain = 10;
        long bundledSeed = 20261206L;
        long timingSeed = 20261208L;
        long otherSeed = 20261209L;
        List<Long> seeds = List.of(bundledSeed, timingSeed, otherSeed);
        return new SeasonStructureConfig(seasonsPerChain, seeds);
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
