package org.tasktelemetry.matchsimulator.league.presentation;

import java.util.List;
import java.util.Objects;

public record AvailabilityGroupView(String title, List<String> lines) {

    public AvailabilityGroupView {
        Objects.requireNonNull(title, "availability group title must not be null");
        Objects.requireNonNull(lines, "availability group lines must not be null");
        lines = List.copyOf(lines);
    }
}
