package org.tasktelemetry.matchsimulator.league.presentation;

import java.util.Objects;

public record SquadPlayerView(String name, String roleLabel, int stars, int rosterIndex) {

    public static final int MIN_STARS = 1;

    public SquadPlayerView {
        Objects.requireNonNull(name, "squad player name must not be null");
        Objects.requireNonNull(roleLabel, "squad player role label must not be null");
        requireAtLeastMinimumStars(name, stars);
        requireNonNegativeRosterIndex(name, rosterIndex);
    }

    private static void requireAtLeastMinimumStars(String name, int stars) {
        if (stars < MIN_STARS) {
            String message = "stars of " + name + " must be at least " + MIN_STARS + ", were " + stars;
            throw new IllegalArgumentException(message);
        }
    }

    private static void requireNonNegativeRosterIndex(String name, int rosterIndex) {
        if (rosterIndex < 0) {
            String message = "roster index of " + name + " must not be negative, was " + rosterIndex;
            throw new IllegalArgumentException(message);
        }
    }
}
