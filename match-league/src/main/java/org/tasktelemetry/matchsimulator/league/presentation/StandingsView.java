package org.tasktelemetry.matchsimulator.league.presentation;

import java.util.List;
import java.util.Objects;

public record StandingsView(String title, List<StandingsLineView> lines) {

    public StandingsView {
        Objects.requireNonNull(title, "standings title must not be null");
        Objects.requireNonNull(lines, "standings lines must not be null");
        lines = List.copyOf(lines);
    }
}
