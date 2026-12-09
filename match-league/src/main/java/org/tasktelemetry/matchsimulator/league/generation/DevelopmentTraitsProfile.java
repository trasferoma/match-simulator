package org.tasktelemetry.matchsimulator.league.generation;

import org.tasktelemetry.matchsimulator.engine.team.DevelopmentTraits;

public record DevelopmentTraitsProfile(int minimumTrait, int maximumTrait) {

    private static final int DEFAULT_MINIMUM_TRAIT = 20;
    private static final int DEFAULT_MAXIMUM_TRAIT = 80;

    public DevelopmentTraitsProfile {
        requireInScale("minimum trait", minimumTrait);
        requireInScale("maximum trait", maximumTrait);
        requireOrdered(minimumTrait, maximumTrait);
    }

    public static DevelopmentTraitsProfile defaults() {
        return new DevelopmentTraitsProfile(DEFAULT_MINIMUM_TRAIT, DEFAULT_MAXIMUM_TRAIT);
    }

    private static void requireInScale(String description, int value) {
        if (value < DevelopmentTraits.MIN_VALUE || value > DevelopmentTraits.MAX_VALUE) {
            throw new IllegalArgumentException(description + " must be between " + DevelopmentTraits.MIN_VALUE
                    + " and " + DevelopmentTraits.MAX_VALUE + ", was " + value);
        }
    }

    private static void requireOrdered(int minimumTrait, int maximumTrait) {
        if (minimumTrait > maximumTrait) {
            throw new IllegalArgumentException("minimum trait " + minimumTrait
                    + " must not exceed maximum trait " + maximumTrait);
        }
    }
}
