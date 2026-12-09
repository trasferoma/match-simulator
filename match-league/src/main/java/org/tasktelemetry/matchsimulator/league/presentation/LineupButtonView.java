package org.tasktelemetry.matchsimulator.league.presentation;

import java.util.Objects;

import org.tasktelemetry.matchsimulator.coach.human.LineupLetter;

public record LineupButtonView(LineupLetter letter, String label, boolean enabled, boolean selected) {

    public LineupButtonView {
        Objects.requireNonNull(letter, "lineup button letter must not be null");
        Objects.requireNonNull(label, "lineup button label must not be null");
    }
}
