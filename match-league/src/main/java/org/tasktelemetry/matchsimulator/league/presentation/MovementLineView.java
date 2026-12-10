package org.tasktelemetry.matchsimulator.league.presentation;

import java.util.Objects;

public record MovementLineView(String teamName, String text) {

    public MovementLineView {
        Objects.requireNonNull(teamName, "movement line team name must not be null");
        Objects.requireNonNull(text, "movement line text must not be null");
    }
}
