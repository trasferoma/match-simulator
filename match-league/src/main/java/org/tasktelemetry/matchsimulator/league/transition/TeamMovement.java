package org.tasktelemetry.matchsimulator.league.transition;

import java.util.Objects;

public record TeamMovement(String teamName, String fromDivision, String toDivision, int finalPosition,
        MovementKind kind) {

    public TeamMovement {
        Objects.requireNonNull(teamName, "movement team name must not be null");
        Objects.requireNonNull(fromDivision, "movement from division must not be null");
        Objects.requireNonNull(toDivision, "movement to division must not be null");
        Objects.requireNonNull(kind, "movement kind must not be null");
        requireNotBlank("team name", teamName);
        requireNotBlank("from division", fromDivision);
        requireNotBlank("to division", toDivision);
        requireFinalPositionFromOne(finalPosition);
        requireDivisionChangeCoherentWithKind(fromDivision, toDivision, kind);
    }

    private static void requireNotBlank(String what, String value) {
        if (value.isBlank()) {
            throw new IllegalArgumentException("movement " + what + " must not be blank");
        }
    }

    private static void requireFinalPositionFromOne(int finalPosition) {
        if (finalPosition < 1) {
            throw new IllegalArgumentException("movement final position is numbered from 1, found " + finalPosition);
        }
    }

    private static void requireDivisionChangeCoherentWithKind(String fromDivision, String toDivision,
            MovementKind kind) {
        boolean changesDivision = !fromDivision.equals(toDivision);
        boolean staysInDivision = kind == MovementKind.STAYED;
        if (changesDivision == staysInDivision) {
            throw new IllegalArgumentException("a " + kind + " movement " + (staysInDivision ? "keeps" : "changes")
                    + " the division, found " + fromDivision + " to " + toDivision);
        }
    }
}
