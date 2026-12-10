package org.tasktelemetry.matchsimulator.league.presentation;

import java.util.List;
import java.util.Objects;

public record SeasonReviewView(
        String title,
        String positionLine,
        String movementLine,
        String cupLine,
        List<MovementLineView> movementLines) {

    public SeasonReviewView {
        Objects.requireNonNull(title, "review view title must not be null");
        Objects.requireNonNull(positionLine, "review view position line must not be null");
        Objects.requireNonNull(movementLine, "review view movement line must not be null");
        Objects.requireNonNull(cupLine, "review view cup line must not be null");
        Objects.requireNonNull(movementLines, "review view movement lines must not be null");
        movementLines = List.copyOf(movementLines);
    }
}
