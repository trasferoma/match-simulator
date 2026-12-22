package org.tasktelemetry.matchsimulator.league.presentation;

import java.util.Objects;

public record CoachCalendarView(String leagueLine, String cupLine) {

    public CoachCalendarView {
        Objects.requireNonNull(leagueLine, "coach league line must not be null");
        Objects.requireNonNull(cupLine, "coach cup line must not be null");
    }
}
