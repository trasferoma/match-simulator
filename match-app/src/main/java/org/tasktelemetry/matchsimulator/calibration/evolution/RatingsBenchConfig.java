package org.tasktelemetry.matchsimulator.calibration.evolution;

import java.util.List;
import java.util.Objects;
import java.util.stream.LongStream;

public record RatingsBenchConfig(List<Long> seeds, int minimumMinutesForCorrelation, RatingTargets targets) {

    public static final int MINIMUM_SEASONS = 5;

    public RatingsBenchConfig {
        Objects.requireNonNull(seeds, "seeds must not be null");
        Objects.requireNonNull(targets, "targets must not be null");
        seeds = List.copyOf(seeds);
        requireAtLeastMinimumSeasons(seeds);
        requirePositive(minimumMinutesForCorrelation);
    }

    public static RatingsBenchConfig defaults() {
        long firstSeed = 20261210L;
        List<Long> seeds = LongStream.range(firstSeed, firstSeed + MINIMUM_SEASONS)
                .boxed()
                .toList();
        int minimumMinutesForCorrelation = 450;
        RatingTargets targets = RatingTargets.defaults();
        return new RatingsBenchConfig(seeds, minimumMinutesForCorrelation, targets);
    }

    private static void requireAtLeastMinimumSeasons(List<Long> seeds) {
        if (seeds.size() < MINIMUM_SEASONS) {
            throw new IllegalArgumentException(
                    "at least " + MINIMUM_SEASONS + " seasons are needed, one per seed, were " + seeds.size());
        }
    }

    private static void requirePositive(int minutes) {
        if (minutes < 1) {
            throw new IllegalArgumentException("minimum minutes for correlation must be positive, was " + minutes);
        }
    }
}
