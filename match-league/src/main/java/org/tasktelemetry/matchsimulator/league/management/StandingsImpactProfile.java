package org.tasktelemetry.matchsimulator.league.management;

public record StandingsImpactProfile(
        int roundsBeforeJudging,
        int roundsToFullInfluence,
        int neutralBandPositions,
        int belowPaceTenths,
        int onTargetPaceTenths,
        int abovePaceTenths) {

    public StandingsImpactProfile {
        requireNonNegative("rounds before judging", roundsBeforeJudging);
        requireAtLeastOneRound(roundsToFullInfluence);
        requireNonNegative("neutral band positions", neutralBandPositions);
        requireNegativeBelowPace(belowPaceTenths);
        requireNonNegative("on target pace", onTargetPaceTenths);
        requireAboveNotLowerThanOnTarget(abovePaceTenths, onTargetPaceTenths);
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

    private static void requireNegativeBelowPace(int belowPaceTenths) {
        if (belowPaceTenths >= 0) {
            throw new IllegalArgumentException("below pace must be negative, found " + belowPaceTenths);
        }
    }

    private static void requireAboveNotLowerThanOnTarget(int abovePaceTenths, int onTargetPaceTenths) {
        if (abovePaceTenths < onTargetPaceTenths) {
            throw new IllegalArgumentException("above pace must not be lower than on target pace, found "
                    + abovePaceTenths + " against " + onTargetPaceTenths);
        }
    }
}
