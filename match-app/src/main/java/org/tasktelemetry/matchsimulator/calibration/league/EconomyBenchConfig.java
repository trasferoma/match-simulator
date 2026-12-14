package org.tasktelemetry.matchsimulator.calibration.league;

import java.util.List;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.league.generation.LeagueProfile;

public record EconomyBenchConfig(int seasonsPerChain, int measuredSeason, List<Long> seeds,
        LeagueProfile leagueProfile, EconomyThresholds thresholds, int driftSeasons) {

    private static final int FIRST_MEASURABLE_SEASON = 2;

    public EconomyBenchConfig {
        Objects.requireNonNull(seeds, "seeds must not be null");
        Objects.requireNonNull(leagueProfile, "league profile must not be null");
        Objects.requireNonNull(thresholds, "thresholds must not be null");
        seeds = List.copyOf(seeds);
        requireAtLeastOneSeed(seeds);
        requireMeasuredSeasonWithinTheChain(seasonsPerChain, measuredSeason);
        requireAtLeastOneDriftSeason(driftSeasons);
    }

    public static EconomyBenchConfig defaults() {
        int seasonsPerChain = 5;
        int measuredSeason = seasonsPerChain;
        long bundledSeed = 20261206L;
        long timingSeed = 20261208L;
        long otherSeed = 20261209L;
        List<Long> seeds = List.of(bundledSeed, timingSeed, otherSeed);
        LeagueProfile leagueProfile = LeagueProfile.defaults();
        EconomyThresholds thresholds = EconomyThresholds.defaults();
        int driftSeasons = 3;
        return new EconomyBenchConfig(seasonsPerChain, measuredSeason, seeds, leagueProfile, thresholds,
                driftSeasons);
    }

    private static void requireAtLeastOneSeed(List<Long> seeds) {
        if (seeds.isEmpty()) {
            throw new IllegalArgumentException("at least one seed is needed");
        }
    }

    private static void requireMeasuredSeasonWithinTheChain(int seasonsPerChain, int measuredSeason) {
        boolean isMeasurable = measuredSeason >= FIRST_MEASURABLE_SEASON && measuredSeason <= seasonsPerChain;
        if (!isMeasurable) {
            throw new IllegalArgumentException("measured season must be between " + FIRST_MEASURABLE_SEASON
                    + " (the first season has no series share) and the " + seasonsPerChain
                    + " seasons of the chain, was " + measuredSeason);
        }
    }

    private static void requireAtLeastOneDriftSeason(int driftSeasons) {
        if (driftSeasons < 1) {
            throw new IllegalArgumentException("drift seasons must be at least 1, was " + driftSeasons);
        }
    }
}
