package org.tasktelemetry.matchsimulator.league.presentation;

import java.util.List;
import java.util.Objects;

public record TrackedRoundView(String title, List<TrackedTeamLineView> lines) {

    public TrackedRoundView {
        Objects.requireNonNull(title, "tracked round title must not be null");
        Objects.requireNonNull(lines, "tracked round lines must not be null");
        if (lines.isEmpty()) {
            throw new IllegalArgumentException("tracked round lines must not be empty");
        }
        lines = List.copyOf(lines);
    }
}
