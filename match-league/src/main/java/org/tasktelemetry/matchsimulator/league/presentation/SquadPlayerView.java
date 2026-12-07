package org.tasktelemetry.matchsimulator.league.presentation;

import java.util.Objects;

public record SquadPlayerView(String name, String roleLabel, int stars) {

    public static final int MIN_STARS = 1;

    public SquadPlayerView {
        Objects.requireNonNull(name, "squad player name must not be null");
        Objects.requireNonNull(roleLabel, "squad player role label must not be null");
        requireAtLeastMinimumStars(name, stars);
    }

    private static void requireAtLeastMinimumStars(String name, int stars) {
        if (stars < MIN_STARS) {
            String message = "stars of " + name + " must be at least " + MIN_STARS + ", were " + stars;
            throw new IllegalArgumentException(message);
        }
    }
}
