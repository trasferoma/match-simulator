package org.tasktelemetry.matchsimulator.league.presentation;

import org.tasktelemetry.matchsimulator.engine.team.DevelopmentTraits;

public record TraitLevelProfile(int lowBelow, int highFrom) {

    private static final int DEFAULT_LOW_BELOW = 40;
    private static final int DEFAULT_HIGH_FROM = 60;

    public TraitLevelProfile {
        requireWithinTraitScale("low below", lowBelow);
        requireWithinTraitScale("high from", highFrom);
        requireLowBelowNotAboveHighFrom(lowBelow, highFrom);
    }

    public static TraitLevelProfile defaults() {
        return new TraitLevelProfile(DEFAULT_LOW_BELOW, DEFAULT_HIGH_FROM);
    }

    public TraitLevel levelOf(int traitValue) {
        if (traitValue < lowBelow) {
            return TraitLevel.LOW;
        }
        if (traitValue >= highFrom) {
            return TraitLevel.HIGH;
        }
        return TraitLevel.MEDIUM;
    }

    private static void requireWithinTraitScale(String threshold, int value) {
        if (value < DevelopmentTraits.MIN_VALUE || value > DevelopmentTraits.MAX_VALUE) {
            throw new IllegalArgumentException(threshold + " threshold must be between "
                    + DevelopmentTraits.MIN_VALUE + " and " + DevelopmentTraits.MAX_VALUE + ", was " + value);
        }
    }

    private static void requireLowBelowNotAboveHighFrom(int lowBelow, int highFrom) {
        if (lowBelow > highFrom) {
            throw new IllegalArgumentException(
                    "low below threshold must not exceed high from threshold, were " + lowBelow + " and " + highFrom);
        }
    }
}
