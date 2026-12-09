package org.tasktelemetry.matchsimulator.league.presentation;

import java.util.Objects;

public record SquadPlayerView(
        int index,
        String name,
        String roleLabel,
        int stars,
        String letter,
        boolean outOfPosition,
        String statusLabel,
        boolean selectable,
        boolean youth) {

    public static final int MIN_STARS = 1;

    public SquadPlayerView {
        Objects.requireNonNull(name, "squad player name must not be null");
        Objects.requireNonNull(roleLabel, "squad player role label must not be null");
        Objects.requireNonNull(letter, "squad player letter must not be null");
        Objects.requireNonNull(statusLabel, "squad player status label must not be null");
        requireAtLeastMinimumStars(name, stars);
        requireNonNegativeIndex(name, index);
    }

    private static void requireAtLeastMinimumStars(String name, int stars) {
        if (stars < MIN_STARS) {
            String message = "stars of " + name + " must be at least " + MIN_STARS + ", were " + stars;
            throw new IllegalArgumentException(message);
        }
    }

    private static void requireNonNegativeIndex(String name, int index) {
        if (index < 0) {
            String message = "index of " + name + " must not be negative, was " + index;
            throw new IllegalArgumentException(message);
        }
    }
}
