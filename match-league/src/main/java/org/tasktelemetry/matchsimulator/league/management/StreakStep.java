package org.tasktelemetry.matchsimulator.league.management;

import java.util.List;
import java.util.Objects;

public record StreakStep(int winningStreak, int losingStreak, List<ApprovalChange> changes) {

    public StreakStep {
        Objects.requireNonNull(changes, "streak step changes must not be null");
        changes = List.copyOf(changes);
        requireNonNegative("winning streak", winningStreak);
        requireNonNegative("losing streak", losingStreak);
    }

    private static void requireNonNegative(String name, int value) {
        if (value < 0) {
            throw new IllegalArgumentException(name + " must not be negative, found " + value);
        }
    }
}
