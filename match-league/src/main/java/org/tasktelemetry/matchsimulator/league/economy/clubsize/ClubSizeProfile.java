package org.tasktelemetry.matchsimulator.league.economy.clubsize;

import java.util.Objects;
import java.util.OptionalInt;

import org.tasktelemetry.matchsimulator.league.economy.ClubSize;

public record ClubSizeProfile(int unexpectedPromotionMarginPositions, ClubSizeStepThresholds smallMedium,
        ClubSizeStepThresholds mediumLarge, int belowSeasonsForDescent, int lowestSeriesSeasonsForLargeDescent) {

    private static final int DEFAULT_UNEXPECTED_PROMOTION_MARGIN_POSITIONS = 3;
    private static final int DEFAULT_SMALL_MEDIUM_GROWTH_POSITIONS = 4;
    private static final int DEFAULT_SMALL_MEDIUM_DESCENT_POSITIONS = 3;
    private static final int DEFAULT_MEDIUM_LARGE_GROWTH_POSITIONS = 11;
    private static final int DEFAULT_MEDIUM_LARGE_DESCENT_POSITIONS = 3;
    private static final int DEFAULT_BELOW_SEASONS_FOR_DESCENT = 2;
    private static final int DEFAULT_LOWEST_SERIES_SEASONS_FOR_LARGE_DESCENT = 3;

    public ClubSizeProfile {
        requireAtLeastOne("unexpected promotion margin positions", unexpectedPromotionMarginPositions);
        Objects.requireNonNull(smallMedium, "small-medium thresholds must not be null");
        Objects.requireNonNull(mediumLarge, "medium-large thresholds must not be null");
        requireAtLeastOne("below seasons for descent", belowSeasonsForDescent);
        requireAtLeastOne("lowest series seasons for large descent", lowestSeriesSeasonsForLargeDescent);
    }

    public static ClubSizeProfile defaults() {
        ClubSizeStepThresholds smallMedium = new ClubSizeStepThresholds(DEFAULT_SMALL_MEDIUM_GROWTH_POSITIONS,
                DEFAULT_SMALL_MEDIUM_DESCENT_POSITIONS);
        ClubSizeStepThresholds mediumLarge = new ClubSizeStepThresholds(DEFAULT_MEDIUM_LARGE_GROWTH_POSITIONS,
                DEFAULT_MEDIUM_LARGE_DESCENT_POSITIONS);
        return new ClubSizeProfile(DEFAULT_UNEXPECTED_PROMOTION_MARGIN_POSITIONS, smallMedium, mediumLarge,
                DEFAULT_BELOW_SEASONS_FOR_DESCENT, DEFAULT_LOWEST_SERIES_SEASONS_FOR_LARGE_DESCENT);
    }

    public OptionalInt growthPositionsOf(ClubSize size) {
        return switch (size) {
            case SMALL -> OptionalInt.of(smallMedium.growthPositions());
            case MEDIUM -> OptionalInt.of(mediumLarge.growthPositions());
            case LARGE -> OptionalInt.empty();
        };
    }

    public OptionalInt descentPositionsOf(ClubSize size) {
        return switch (size) {
            case SMALL -> OptionalInt.empty();
            case MEDIUM -> OptionalInt.of(smallMedium.descentPositions());
            case LARGE -> OptionalInt.of(mediumLarge.descentPositions());
        };
    }

    private static void requireAtLeastOne(String name, int value) {
        if (value < 1) {
            throw new IllegalArgumentException(name + " must be at least 1, found " + value);
        }
    }
}
