package org.tasktelemetry.matchsimulator.summary;

import java.util.Objects;

import org.tasktelemetry.matchsimulator.engine.team.Role;

public record PlayerRating(String teamName, String playerName, Role role, int minutes, int ratingTenths) {

    public static final int MIN_RATING_TENTHS = 30;
    public static final int MAX_RATING_TENTHS = 100;

    public PlayerRating {
        Objects.requireNonNull(teamName, "rating team name must not be null");
        Objects.requireNonNull(playerName, "rating player name must not be null");
        Objects.requireNonNull(role, "rating role must not be null");
        requireNotBlank("team name", teamName);
        requireNotBlank("player name", playerName);
        requirePositiveMinutes(minutes);
        requireRatingInScale(ratingTenths);
    }

    private static void requireNotBlank(String field, String value) {
        if (value.isBlank()) {
            throw new IllegalArgumentException("rating " + field + " must not be blank");
        }
    }

    private static void requirePositiveMinutes(int minutes) {
        if (minutes < 1) {
            throw new IllegalArgumentException("rating minutes must be positive, was " + minutes);
        }
    }

    private static void requireRatingInScale(int ratingTenths) {
        if (ratingTenths < MIN_RATING_TENTHS || ratingTenths > MAX_RATING_TENTHS) {
            throw new IllegalArgumentException("rating must be between " + MIN_RATING_TENTHS + " and "
                    + MAX_RATING_TENTHS + " tenths, was " + ratingTenths);
        }
    }
}
