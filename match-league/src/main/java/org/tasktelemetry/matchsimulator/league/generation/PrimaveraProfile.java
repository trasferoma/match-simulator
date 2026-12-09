package org.tasktelemetry.matchsimulator.league.generation;

import java.util.IllegalFormatException;
import java.util.Locale;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.engine.team.Player;

public record PrimaveraProfile(int minimumAge, int maximumAge, int attributeSpread, String namePattern) {

    private static final int DEFAULT_MINIMUM_AGE = 15;
    private static final int DEFAULT_MAXIMUM_AGE = 17;
    private static final int DEFAULT_ATTRIBUTE_SPREAD = 3;
    private static final String DEFAULT_NAME_PATTERN = "Primavera %d.%d";

    public PrimaveraProfile {
        requireAgeInRange("minimum age", minimumAge);
        requireAgeInRange("maximum age", maximumAge);
        requireOrderedAges(minimumAge, maximumAge);
        requireNotNegative(attributeSpread);
        Objects.requireNonNull(namePattern, "name pattern must not be null");
        requireUsableNamePattern(namePattern);
    }

    public static PrimaveraProfile defaults() {
        int minimumAge = DEFAULT_MINIMUM_AGE;
        int maximumAge = DEFAULT_MAXIMUM_AGE;
        int attributeSpread = DEFAULT_ATTRIBUTE_SPREAD;
        String namePattern = DEFAULT_NAME_PATTERN;
        return new PrimaveraProfile(minimumAge, maximumAge, attributeSpread, namePattern);
    }

    public String nameOf(int round, int number) {
        return String.format(Locale.ROOT, namePattern, round, number);
    }

    private static void requireAgeInRange(String name, int age) {
        if (age < Player.MIN_AGE || age > Player.MAX_AGE) {
            throw new IllegalArgumentException(name + " must be between " + Player.MIN_AGE + " and "
                    + Player.MAX_AGE + ", was " + age);
        }
    }

    private static void requireOrderedAges(int minimumAge, int maximumAge) {
        if (minimumAge > maximumAge) {
            throw new IllegalArgumentException("minimum age must not be above maximum age, were " + minimumAge
                    + " and " + maximumAge);
        }
    }

    private static void requireNotNegative(int attributeSpread) {
        if (attributeSpread < 0) {
            throw new IllegalArgumentException("attribute spread must not be negative, was " + attributeSpread);
        }
    }

    private static void requireUsableNamePattern(String namePattern) {
        String first = formatOrReject(namePattern, 1, 1);
        String second = formatOrReject(namePattern, 1, 2);
        if (first.isBlank()) {
            throw new IllegalArgumentException("name pattern must give a non blank name, was " + namePattern);
        }
        if (first.equals(second)) {
            throw new IllegalArgumentException("name pattern must use the progressive number, was " + namePattern);
        }
    }

    private static String formatOrReject(String namePattern, int round, int number) {
        try {
            return String.format(Locale.ROOT, namePattern, round, number);
        } catch (IllegalFormatException exception) {
            throw new IllegalArgumentException(
                    "name pattern must format a round and a number, was " + namePattern, exception);
        }
    }
}
