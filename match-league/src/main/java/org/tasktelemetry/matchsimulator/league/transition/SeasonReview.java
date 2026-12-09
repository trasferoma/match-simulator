package org.tasktelemetry.matchsimulator.league.transition;

import java.util.Objects;

public record SeasonReview(String userTeamName, String division, int finalPosition, MovementKind userMovement,
        String destinationDivision, CupSummary cup, SeasonMovements movements) {

    public SeasonReview {
        Objects.requireNonNull(userTeamName, "review user team name must not be null");
        Objects.requireNonNull(division, "review division must not be null");
        Objects.requireNonNull(userMovement, "review user movement must not be null");
        Objects.requireNonNull(destinationDivision, "review destination division must not be null");
        Objects.requireNonNull(cup, "review cup must not be null");
        Objects.requireNonNull(movements, "review movements must not be null");
        requireNotBlank("user team name", userTeamName);
        requireNotBlank("division", division);
        requireNotBlank("destination division", destinationDivision);
        requireFinalPositionFromOne(finalPosition);
        requireDestinationCoherentWithMovement(division, destinationDivision, userMovement);
    }

    private static void requireNotBlank(String what, String value) {
        if (value.isBlank()) {
            throw new IllegalArgumentException("review " + what + " must not be blank");
        }
    }

    private static void requireFinalPositionFromOne(int finalPosition) {
        if (finalPosition < 1) {
            throw new IllegalArgumentException("review final position is numbered from 1, found " + finalPosition);
        }
    }

    private static void requireDestinationCoherentWithMovement(String division, String destinationDivision,
            MovementKind userMovement) {
        boolean changesDivision = !division.equals(destinationDivision);
        boolean staysInDivision = userMovement == MovementKind.STAYED;
        if (changesDivision == staysInDivision) {
            throw new IllegalArgumentException("a " + userMovement + " user team "
                    + (staysInDivision ? "keeps" : "changes") + " the division, found " + division
                    + " to " + destinationDivision);
        }
    }
}
