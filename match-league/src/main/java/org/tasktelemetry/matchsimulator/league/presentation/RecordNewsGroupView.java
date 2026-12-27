package org.tasktelemetry.matchsimulator.league.presentation;

import java.util.List;
import java.util.Objects;

public record RecordNewsGroupView(String title, List<RecordNewsLineView> lines) {

    public RecordNewsGroupView {
        Objects.requireNonNull(title, "record news group title must not be null");
        Objects.requireNonNull(lines, "record news group lines must not be null");
        lines = List.copyOf(lines);
    }
}
