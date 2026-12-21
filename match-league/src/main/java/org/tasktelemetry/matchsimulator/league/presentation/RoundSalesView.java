package org.tasktelemetry.matchsimulator.league.presentation;

import java.util.List;
import java.util.Objects;

public record RoundSalesView(String title, List<String> lines) {

    public RoundSalesView {
        Objects.requireNonNull(title, "round sales title must not be null");
        Objects.requireNonNull(lines, "round sales lines must not be null");
        lines = List.copyOf(lines);
    }
}
