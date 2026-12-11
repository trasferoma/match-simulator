package org.tasktelemetry.matchsimulator.league.history;

import java.util.Objects;

import org.tasktelemetry.matchsimulator.league.transition.CupSummary;

public record UserSeasonOutcome(String division, int finalPosition, CupSummary cup) {

    private static final int FIRST_POSITION = 1;

    public UserSeasonOutcome {
        Objects.requireNonNull(division, "outcome division must not be null");
        Objects.requireNonNull(cup, "outcome cup summary must not be null");
        requireDivisionNotBlank(division);
        requirePositionFromOne(finalPosition);
    }

    private static void requireDivisionNotBlank(String division) {
        if (division.isBlank()) {
            throw new IllegalArgumentException("outcome division must not be blank");
        }
    }

    private static void requirePositionFromOne(int finalPosition) {
        if (finalPosition < FIRST_POSITION) {
            throw new IllegalArgumentException("outcome final position starts from " + FIRST_POSITION + ", was "
                    + finalPosition);
        }
    }
}
