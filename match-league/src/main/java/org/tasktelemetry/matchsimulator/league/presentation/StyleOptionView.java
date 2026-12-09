package org.tasktelemetry.matchsimulator.league.presentation;

import java.util.Objects;

public record StyleOptionView(int index, String label, boolean selected) {

    public StyleOptionView {
        Objects.requireNonNull(label, "style option label must not be null");
        if (index < 0) {
            throw new IllegalArgumentException("style option index must not be negative, was " + index);
        }
    }
}
