package org.tasktelemetry.matchsimulator.calibration.moment;

import java.util.random.RandomGenerator;
import java.util.random.RandomGeneratorFactory;

import org.tasktelemetry.matchsimulator.summary.analysis.moment.MomentReadingConfig;

public record MomentBenchConfig(int seasons, long baseSeed, double noticePercentile, double criticalPercentile,
        int recentWindowMinutes, int sampleCount) {

    private static final String SEED_ALGORITHM = "L64X128MixRandom";
    private static final double MAXIMUM_PERCENTILE = 100.0;

    public MomentBenchConfig {
        requireAtLeastOne("seasons", seasons);
        requireAtLeastOne("recent window minutes", recentWindowMinutes);
        requireAtLeastOne("sample count", sampleCount);
        requireOrderedPercentiles(noticePercentile, criticalPercentile);
    }

    public static MomentBenchConfig defaults() {
        int seasons = 10;
        long baseSeed = 42L;
        double noticePercentile = 90.0;
        double criticalPercentile = 97.0;
        int recentWindowMinutes = MomentReadingConfig.defaults().recentWindowMinutes();
        int sampleCount = 10;
        return new MomentBenchConfig(seasons, baseSeed, noticePercentile, criticalPercentile, recentWindowMinutes,
                sampleCount);
    }

    public RandomGenerator newSeedSequence() {
        RandomGeneratorFactory<RandomGenerator> factory = RandomGeneratorFactory.of(SEED_ALGORITHM);
        return factory.create(baseSeed);
    }

    public MomentReadingConfig readingConfig() {
        MomentReadingConfig defaults = MomentReadingConfig.defaults();
        return new MomentReadingConfig(recentWindowMinutes, defaults.minimumPlayedMinutes(),
                defaults.checkEveryMinutes(), defaults.maxFindings(), defaults.thresholds(),
                defaults.quietMinutes(), defaults.levers(), defaults.priority());
    }

    public MomentBenchConfig withSeasons(int newSeasons) {
        return new MomentBenchConfig(newSeasons, baseSeed, noticePercentile, criticalPercentile,
                recentWindowMinutes, sampleCount);
    }

    public MomentBenchConfig withBaseSeed(long newBaseSeed) {
        return new MomentBenchConfig(seasons, newBaseSeed, noticePercentile, criticalPercentile,
                recentWindowMinutes, sampleCount);
    }

    public MomentBenchConfig withSampleCount(int newSampleCount) {
        return new MomentBenchConfig(seasons, baseSeed, noticePercentile, criticalPercentile,
                recentWindowMinutes, newSampleCount);
    }

    public MomentBenchConfig withPercentiles(double newNoticePercentile, double newCriticalPercentile) {
        return new MomentBenchConfig(seasons, baseSeed, newNoticePercentile, newCriticalPercentile,
                recentWindowMinutes, sampleCount);
    }

    private static void requireAtLeastOne(String name, int value) {
        if (value < 1) {
            throw new IllegalArgumentException(name + " must be at least 1, was " + value);
        }
    }

    private static void requireOrderedPercentiles(double notice, double critical) {
        boolean isOrdered = notice > 0.0 && notice < critical && critical <= MAXIMUM_PERCENTILE;
        if (!isOrdered) {
            throw new IllegalArgumentException("percentiles must satisfy 0 < notice < critical <= 100, were "
                    + notice + ", " + critical);
        }
    }
}
