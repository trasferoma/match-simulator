package org.tasktelemetry.matchsimulator.league.presentation;

import java.util.List;
import java.util.Objects;

public record PastRatingsView(String title, List<String> lines) {

    private static final String NO_TITLE = "";
    private static final List<String> NO_LINES = List.of();
    private static final PastRatingsView NONE = new PastRatingsView(NO_TITLE, NO_LINES);

    public PastRatingsView {
        Objects.requireNonNull(title, "past ratings title must not be null");
        Objects.requireNonNull(lines, "past ratings lines must not be null");
        lines = List.copyOf(lines);
    }

    public static PastRatingsView none() {
        return NONE;
    }
}
