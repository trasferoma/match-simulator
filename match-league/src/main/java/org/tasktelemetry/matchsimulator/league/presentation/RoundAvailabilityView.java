package org.tasktelemetry.matchsimulator.league.presentation;

import java.util.List;
import java.util.Objects;

public record RoundAvailabilityView(String title, List<AvailabilityGroupView> groups, List<String> saleLines) {

    private static final List<String> NO_SALE_LINES = List.of();

    public RoundAvailabilityView(String title, List<AvailabilityGroupView> groups) {
        this(title, groups, NO_SALE_LINES);
    }

    public RoundAvailabilityView {
        Objects.requireNonNull(title, "round availability title must not be null");
        Objects.requireNonNull(groups, "round availability groups must not be null");
        Objects.requireNonNull(saleLines, "round availability sale lines must not be null");
        groups = List.copyOf(groups);
        saleLines = List.copyOf(saleLines);
    }
}
