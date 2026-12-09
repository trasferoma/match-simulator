package org.tasktelemetry.matchsimulator.league.rating;

import java.util.Comparator;
import java.util.Objects;

public record PlayerKey(String teamName, String playerName) implements Comparable<PlayerKey> {

    private static final Comparator<PlayerKey> BY_TEAM_THEN_PLAYER = Comparator
            .comparing(PlayerKey::teamName)
            .thenComparing(PlayerKey::playerName);

    public PlayerKey {
        Objects.requireNonNull(teamName, "player key team name must not be null");
        Objects.requireNonNull(playerName, "player key player name must not be null");
        requireNotBlank("team name", teamName);
        requireNotBlank("player name", playerName);
    }

    @Override
    public int compareTo(PlayerKey other) {
        return BY_TEAM_THEN_PLAYER.compare(this, other);
    }

    private static void requireNotBlank(String field, String value) {
        if (value.isBlank()) {
            throw new IllegalArgumentException("player key " + field + " must not be blank");
        }
    }
}
