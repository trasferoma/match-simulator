package org.tasktelemetry.matchsimulator.league.presentation;

import java.util.List;
import java.util.Objects;

public record RoundAvailabilityView(String title, List<AvailabilityGroupView> groups) {

    public RoundAvailabilityView {
        Objects.requireNonNull(title, "round availability title must not be null");
        Objects.requireNonNull(groups, "round availability groups must not be null");
        groups = List.copyOf(groups);
    }
}
