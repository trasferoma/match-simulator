package org.tasktelemetry.matchsimulator.league.management;

public record StandingsImpactProfile(
        int roundsBeforeJudging,
        int roundsToFullInfluence,
        int targetMarginPositions,
        int missedPaceTenths,
        int reachedPaceTenths) {

    public StandingsImpactProfile {
        requireNonNegative("rounds before judging", roundsBeforeJudging);
        requireAtLeastOneRound(roundsToFullInfluence);
        requireNonNegative("target margin positions", targetMarginPositions);
        requireNegativeMissedPace(missedPaceTenths);
        requireNonNegative("reached pace", reachedPaceTenths);
    }

    private static void requireNonNegative(String name, int value) {
        if (value < 0) {
            throw new IllegalArgumentException(name + " must not be negative, found " + value);
        }
    }

    private static void requireAtLeastOneRound(int roundsToFullInfluence) {
        if (roundsToFullInfluence < 1) {
            throw new IllegalArgumentException("rounds to full influence must be at least 1, found "
                    + roundsToFullInfluence);
        }
    }

    private static void requireNegativeMissedPace(int missedPaceTenths) {
        if (missedPaceTenths >= 0) {
            throw new IllegalArgumentException("missed pace must be negative, found " + missedPaceTenths);
        }
    }
}
