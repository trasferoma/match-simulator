package org.tasktelemetry.matchsimulator.league.generation;

import java.util.Objects;

import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.PlayerAttributes;

public record ReplacementProfile(
        int fallbackStrength,
        int minimumAge,
        int maximumAge,
        int individualVariation,
        int levelDiscount,
        AgeProfile ageProfile) {

    private static final int DEFAULT_FALLBACK_STRENGTH = 50;
    private static final int DEFAULT_MINIMUM_AGE = 16;
    private static final int DEFAULT_MAXIMUM_AGE = 19;
    private static final int DEFAULT_INDIVIDUAL_VARIATION = 3;
    private static final int DEFAULT_LEVEL_DISCOUNT = 8;

    public ReplacementProfile {
        Objects.requireNonNull(ageProfile, "age profile must not be null");
        requireStrengthInScale(fallbackStrength);
        requireAgesAllowedForPlayers(minimumAge, maximumAge);
        requireNotNegative("individual variation", individualVariation);
        requireNotNegative("level discount", levelDiscount);
    }

    public static ReplacementProfile defaults() {
        AgeProfile ageProfile = AgeProfile.defaults();
        return new ReplacementProfile(
                DEFAULT_FALLBACK_STRENGTH,
                DEFAULT_MINIMUM_AGE,
                DEFAULT_MAXIMUM_AGE,
                DEFAULT_INDIVIDUAL_VARIATION,
                DEFAULT_LEVEL_DISCOUNT,
                ageProfile);
    }

    private static void requireStrengthInScale(int strength) {
        boolean isInScale = strength >= PlayerAttributes.MIN_VALUE && strength <= PlayerAttributes.MAX_VALUE;
        if (!isInScale) {
            throw new IllegalArgumentException("fallback strength must be between " + PlayerAttributes.MIN_VALUE
                    + " and " + PlayerAttributes.MAX_VALUE + ", was " + strength);
        }
    }

    private static void requireAgesAllowedForPlayers(int minimumAge, int maximumAge) {
        boolean isOrdered = minimumAge <= maximumAge;
        boolean isAllowed = minimumAge >= Player.MIN_AGE && maximumAge <= Player.MAX_AGE;
        if (!isOrdered || !isAllowed) {
            throw new IllegalArgumentException("replacement ages must be ordered and lie between " + Player.MIN_AGE
                    + " and " + Player.MAX_AGE + ", was " + minimumAge + " to " + maximumAge);
        }
    }

    private static void requireNotNegative(String name, int value) {
        if (value < 0) {
            throw new IllegalArgumentException(name + " must not be negative, was " + value);
        }
    }
}
