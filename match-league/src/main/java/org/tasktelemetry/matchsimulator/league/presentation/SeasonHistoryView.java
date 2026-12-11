package org.tasktelemetry.matchsimulator.league.presentation;

import java.util.List;
import java.util.Objects;

public record SeasonHistoryView(String title, String emptyText, List<SeasonHistoryLineView> lines) {

    public SeasonHistoryView {
        Objects.requireNonNull(title, "history title must not be null");
        Objects.requireNonNull(emptyText, "history empty text must not be null");
        Objects.requireNonNull(lines, "history lines must not be null");
        lines = List.copyOf(lines);
    }
}
