package org.tasktelemetry.matchsimulator.league.presentation;

import java.util.Objects;

public record PlayerSkillView(String label, int value, int maxValue) {

    public PlayerSkillView {
        Objects.requireNonNull(label, "player skill label must not be null");
        requireValueWithinMaxValue(label, value, maxValue);
    }

    private static void requireValueWithinMaxValue(String label, int value, int maxValue) {
        if (value > maxValue) {
            String message = "value of " + label + " must not exceed " + maxValue + ", was " + value;
            throw new IllegalArgumentException(message);
        }
    }
}
