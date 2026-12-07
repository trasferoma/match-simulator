package org.tasktelemetry.matchsimulator.league.model;

import java.util.Objects;

public record Fixture(String home, String away) {

    public Fixture {
        Objects.requireNonNull(home, "fixture home must not be null");
        Objects.requireNonNull(away, "fixture away must not be null");
        requireNotBlank("home", home);
        requireNotBlank("away", away);
        requireDifferentTeams(home, away);
    }

    private static void requireNotBlank(String side, String teamName) {
        if (teamName.isBlank()) {
            throw new IllegalArgumentException("fixture " + side + " must not be blank");
        }
    }

    private static void requireDifferentTeams(String home, String away) {
        if (home.equals(away)) {
            throw new IllegalArgumentException("a team cannot play against itself: " + home);
        }
    }
}
