package org.tasktelemetry.matchsimulator.league.presentation;

import java.util.List;
import java.util.Objects;

public record CupBracketColumnView(String name, List<CupBracketSlotView> slots) {

    public CupBracketColumnView {
        Objects.requireNonNull(name, "cup bracket column name must not be null");
        Objects.requireNonNull(slots, "cup bracket column slots must not be null");
        slots = List.copyOf(slots);
    }
}
