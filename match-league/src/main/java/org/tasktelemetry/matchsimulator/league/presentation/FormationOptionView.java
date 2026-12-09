package org.tasktelemetry.matchsimulator.league.presentation;

import java.util.Objects;

public record FormationOptionView(int index, String label, boolean selected) {

    public FormationOptionView {
        Objects.requireNonNull(label, "formation option label must not be null");
        if (index < 0) {
            throw new IllegalArgumentException("formation option index must not be negative, was " + index);
        }
    }
}
