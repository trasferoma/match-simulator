package org.tasktelemetry.matchsimulator.league.presentation;

import java.util.Objects;

public record SeasonHistoryLineView(String seasonLine, String cupLine, String scorersLine, String goalkeepersLine) {

    private static final String NO_TEXT = "";

    public SeasonHistoryLineView {
        Objects.requireNonNull(seasonLine, "history season line must not be null");
        Objects.requireNonNull(cupLine, "history cup line must not be null");
        Objects.requireNonNull(scorersLine, "history scorers line must not be null");
        Objects.requireNonNull(goalkeepersLine, "history goalkeepers line must not be null");
    }

    public SeasonHistoryLineView(String seasonLine, String cupLine) {
        this(seasonLine, cupLine, NO_TEXT, NO_TEXT);
    }
}
