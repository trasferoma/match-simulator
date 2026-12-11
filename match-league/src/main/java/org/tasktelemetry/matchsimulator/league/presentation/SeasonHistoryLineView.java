package org.tasktelemetry.matchsimulator.league.presentation;

import java.util.Objects;

public record SeasonHistoryLineView(String seasonLine, String cupLine) {

    public SeasonHistoryLineView {
        Objects.requireNonNull(seasonLine, "history season line must not be null");
        Objects.requireNonNull(cupLine, "history cup line must not be null");
    }
}
