package org.tasktelemetry.matchsimulator.league.presentation;

import java.util.Objects;

import org.tasktelemetry.matchsimulator.league.management.morale.TrainingChoice;

public record TrainingButtonView(TrainingChoice choice, String label, String note, String confirmation,
        boolean enabled) {

    public TrainingButtonView {
        Objects.requireNonNull(choice, "training choice must not be null");
        Objects.requireNonNull(label, "training label must not be null");
        Objects.requireNonNull(note, "training note must not be null");
        Objects.requireNonNull(confirmation, "training confirmation must not be null");
    }
}
