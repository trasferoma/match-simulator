package org.tasktelemetry.matchsimulator.league.presentation;

import java.util.List;
import java.util.Objects;

public record RecordBoardGroupView(String title, List<RecordLineView> lines) {

    public RecordBoardGroupView {
        Objects.requireNonNull(title, "record board group title must not be null");
        Objects.requireNonNull(lines, "record board group lines must not be null");
        lines = List.copyOf(lines);
    }
}
