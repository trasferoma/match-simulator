package org.tasktelemetry.matchsimulator.league.cup;

import java.util.Objects;

import org.tasktelemetry.matchsimulator.league.model.Fixture;

public record UserCupMatch(int turn, int survivorsAtStart, Fixture tie, long seed) {

    private static final int MINIMUM_SURVIVORS_IN_A_TIE = 2;

    public UserCupMatch {
        Objects.requireNonNull(tie, "user cup match tie must not be null");
        requireTurnFromOne(turn);
        requireEnoughSurvivors(survivorsAtStart);
    }

    private static void requireTurnFromOne(int turn) {
        if (turn < 1) {
            throw new IllegalArgumentException("a cup turn is numbered from 1, found " + turn);
        }
    }

    private static void requireEnoughSurvivors(int survivorsAtStart) {
        if (survivorsAtStart < MINIMUM_SURVIVORS_IN_A_TIE) {
            throw new IllegalArgumentException("a cup turn starts with at least " + MINIMUM_SURVIVORS_IN_A_TIE
                    + " survivors, found " + survivorsAtStart);
        }
    }
}
