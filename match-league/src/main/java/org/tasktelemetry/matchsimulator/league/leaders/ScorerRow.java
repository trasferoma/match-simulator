package org.tasktelemetry.matchsimulator.league.leaders;

import java.util.Objects;

import org.tasktelemetry.matchsimulator.league.rating.PlayerKey;

public record ScorerRow(int position, PlayerKey player, int goals, int minutes, int matches) {

    public ScorerRow {
        Objects.requireNonNull(player, "scorer row player must not be null");
        requireAtLeast("position", 1, position);
        requireAtLeast("goals", 0, goals);
        requireAtLeast("minutes", 0, minutes);
        requireAtLeast("matches", 1, matches);
    }

    private static void requireAtLeast(String field, int minimum, int value) {
        if (value < minimum) {
            throw new IllegalArgumentException(
                    "scorer row " + field + " must be at least " + minimum + ", was " + value);
        }
    }
}
