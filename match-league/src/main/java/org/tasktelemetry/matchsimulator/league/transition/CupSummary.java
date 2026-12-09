package org.tasktelemetry.matchsimulator.league.transition;

import java.util.Objects;

public record CupSummary(CupResultKind kind, int turn, int survivorsAtStart) {

    private static final int MINIMUM_SURVIVORS_IN_A_TIE = 2;

    public CupSummary {
        Objects.requireNonNull(kind, "cup summary kind must not be null");
        requireNotNegative("turn", turn);
        requireNotNegative("survivors at start", survivorsAtStart);
        requireEliminationDetails(kind, turn, survivorsAtStart);
    }

    private static void requireNotNegative(String what, int value) {
        if (value < 0) {
            throw new IllegalArgumentException("cup summary " + what + " must not be negative, found " + value);
        }
    }

    private static void requireEliminationDetails(CupResultKind kind, int turn, int survivorsAtStart) {
        if (kind != CupResultKind.ELIMINATED) {
            return;
        }
        if (turn < 1 || survivorsAtStart < MINIMUM_SURVIVORS_IN_A_TIE) {
            throw new IllegalArgumentException("an eliminated team names the turn from 1 and at least "
                    + MINIMUM_SURVIVORS_IN_A_TIE + " survivors at its start, found turn " + turn
                    + " and " + survivorsAtStart + " survivors");
        }
    }
}
