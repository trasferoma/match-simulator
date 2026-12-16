package org.tasktelemetry.matchsimulator.calibration.league;

import java.util.List;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.league.generation.LeagueProfile;

public record MarketBenchConfig(int seasonsPerChain, int measuredSeason, List<Long> seeds,
        LeagueProfile leagueProfile, EconomyThresholds thresholds, int wealthGroupPercent) {

    private static final int FIRST_MEASURABLE_SEASON = 2;
    private static final int MIN_WEALTH_GROUP_PERCENT = 1;
    private static final int MAX_WEALTH_GROUP_PERCENT = 50;

    public MarketBenchConfig {
        Objects.requireNonNull(seeds, "seeds must not be null");
        Objects.requireNonNull(leagueProfile, "league profile must not be null");
        Objects.requireNonNull(thresholds, "thresholds must not be null");
        seeds = List.copyOf(seeds);
        requireAtLeastOneSeed(seeds);
        requireMeasuredSeasonWithinTheChain(seasonsPerChain, measuredSeason);
        requireWealthGroupPercentWithinBounds(wealthGroupPercent);
    }

    public static MarketBenchConfig defaults() {
        int seasonsPerChain = 10;
        int measuredSeason = seasonsPerChain;
        long bundledSeed = 20261206L;
        long timingSeed = 20261208L;
        long otherSeed = 20261209L;
        List<Long> seeds = List.of(bundledSeed, timingSeed, otherSeed);
        LeagueProfile leagueProfile = LeagueProfile.defaults();
        EconomyThresholds thresholds = EconomyThresholds.defaults();
        int wealthGroupPercent = 25;
        return new MarketBenchConfig(seasonsPerChain, measuredSeason, seeds, leagueProfile, thresholds,
                wealthGroupPercent);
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

    private static void requireWealthGroupPercentWithinBounds(int wealthGroupPercent) {
        if (wealthGroupPercent < MIN_WEALTH_GROUP_PERCENT || wealthGroupPercent > MAX_WEALTH_GROUP_PERCENT) {
            throw new IllegalArgumentException("wealth group percent must be between "
                    + MIN_WEALTH_GROUP_PERCENT + " and " + MAX_WEALTH_GROUP_PERCENT + ", was "
                    + wealthGroupPercent);
        }
    }
}
