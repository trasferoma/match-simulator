package org.tasktelemetry.matchsimulator.league.market;

import org.tasktelemetry.matchsimulator.engine.team.DevelopmentTraits;
import org.tasktelemetry.matchsimulator.engine.team.Player;

public record MarketSizeProfile(
        int openingFreeAgentsPerSeries,
        int seasonStartPlayersPerSeries,
        int talentPercent,
        int talentMinimumGrowth,
        int exitsPerSeason,
        int unsoldSeasonsBeforeExit,
        int minimumAge,
        int maximumAge) {

    private static final int MAXIMUM_PERCENT = 100;

    public MarketSizeProfile {
        requirePositive("opening free agents per series", openingFreeAgentsPerSeries);
        requirePositive("season start players per series", seasonStartPlayersPerSeries);
        requirePositive("exits per season", exitsPerSeason);
        requirePositive("unsold seasons before exit", unsoldSeasonsBeforeExit);
        requireBetween("talent percent", talentPercent, 1, MAXIMUM_PERCENT);
        requireBetween("talent minimum growth", talentMinimumGrowth, DevelopmentTraits.MIN_VALUE,
                DevelopmentTraits.MAX_VALUE);
        requireBetween("minimum age", minimumAge, Player.MIN_AGE, Player.MAX_AGE);
        requireBetween("maximum age", maximumAge, Player.MIN_AGE, Player.MAX_AGE);
        requireMinimumAgeNotAboveMaximum(minimumAge, maximumAge);
    }

    private static void requirePositive(String name, int value) {
        if (value <= 0) {
            throw new IllegalArgumentException(name + " must be positive, found " + value);
        }
    }

    private static void requireBetween(String name, int value, int minimum, int maximum) {
        if (value < minimum || value > maximum) {
            throw new IllegalArgumentException(name + " must be between " + minimum + " and " + maximum
                    + ", found " + value);
        }
    }

    private static void requireMinimumAgeNotAboveMaximum(int minimumAge, int maximumAge) {
        if (minimumAge > maximumAge) {
            throw new IllegalArgumentException("minimum age " + minimumAge + " must not exceed maximum age "
                    + maximumAge);
        }
    }
}
