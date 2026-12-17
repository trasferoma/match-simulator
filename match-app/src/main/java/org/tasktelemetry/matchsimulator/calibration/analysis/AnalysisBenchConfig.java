package org.tasktelemetry.matchsimulator.calibration.analysis;

import java.util.Objects;
import java.util.random.RandomGenerator;
import java.util.random.RandomGeneratorFactory;

import org.tasktelemetry.matchsimulator.engine.team.PlayerAttributes;

public record AnalysisBenchConfig(int seasons, int matrixSamples, int matrixStrength, long baseSeed,
        SeverityPercentiles percentiles, int sampleCount) {

    private static final String SEED_ALGORITHM = "L64X128MixRandom";

    public AnalysisBenchConfig {
        requireAtLeast("seasons", seasons, 1);
        requireAtLeast("matrix samples", matrixSamples, 2);
        requireInScale("matrix strength", matrixStrength);
        Objects.requireNonNull(percentiles, "percentiles must not be null");
        requireAtLeast("sample count", sampleCount, 1);
    }

    public static AnalysisBenchConfig defaults() {
        int seasons = 10;
        int matrixSamples = 2000;
        int matrixStrength = 68;
        long baseSeed = 42L;
        SeverityPercentiles percentiles = new SeverityPercentiles(90.0, 95.0, 99.0);
        int sampleCount = 16;
        return new AnalysisBenchConfig(seasons, matrixSamples, matrixStrength, baseSeed, percentiles, sampleCount);
    }

    public RandomGenerator newSeedSequence() {
        RandomGeneratorFactory<RandomGenerator> factory = RandomGeneratorFactory.of(SEED_ALGORITHM);
        return factory.create(baseSeed);
    }

    public AnalysisBenchConfig withSeasons(int newSeasons) {
        return new AnalysisBenchConfig(newSeasons, matrixSamples, matrixStrength, baseSeed, percentiles, sampleCount);
    }

    public AnalysisBenchConfig withMatrixSamples(int newMatrixSamples) {
        return new AnalysisBenchConfig(seasons, newMatrixSamples, matrixStrength, baseSeed, percentiles,
                sampleCount);
    }

    public AnalysisBenchConfig withBaseSeed(long newBaseSeed) {
        return new AnalysisBenchConfig(seasons, matrixSamples, matrixStrength, newBaseSeed, percentiles,
                sampleCount);
    }

    public AnalysisBenchConfig withSampleCount(int newSampleCount) {
        return new AnalysisBenchConfig(seasons, matrixSamples, matrixStrength, baseSeed, percentiles,
                newSampleCount);
    }

    private static void requireAtLeast(String name, int value, int minimum) {
        if (value < minimum) {
            throw new IllegalArgumentException(name + " must be at least " + minimum + ", was " + value);
        }
    }

    private static void requireInScale(String name, int value) {
        boolean isInScale = value >= PlayerAttributes.MIN_VALUE && value <= PlayerAttributes.MAX_VALUE;
        if (!isInScale) {
            throw new IllegalArgumentException(name + " must be between " + PlayerAttributes.MIN_VALUE + " and "
                    + PlayerAttributes.MAX_VALUE + ", was " + value);
        }
    }

    public record SeverityPercentiles(double moderate, double strong, double extreme) {

        public SeverityPercentiles {
            requireInRange("moderate percentile", moderate);
            requireInRange("strong percentile", strong);
            requireInRange("extreme percentile", extreme);
            requireIncreasing(moderate, strong, extreme);
        }

        private static void requireInRange(String name, double value) {
            boolean isInRange = value > 0.0 && value <= 100.0;
            if (!isInRange) {
                throw new IllegalArgumentException(name + " must be above 0 and at most 100, was " + value);
            }
        }

        private static void requireIncreasing(double moderate, double strong, double extreme) {
            boolean isIncreasing = moderate < strong && strong < extreme;
            if (!isIncreasing) {
                throw new IllegalArgumentException("percentiles must satisfy moderate < strong < extreme, were "
                        + moderate + ", " + strong + ", " + extreme);
            }
        }
    }
}
