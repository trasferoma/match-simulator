package org.tasktelemetry.matchsimulator.league.presentation;

public enum CupRoundName {
    PRELIMINARY_ROUND(CupEliminationPlace.AT_PRELIMINARY_ROUND),
    ROUND_OF_32(CupEliminationPlace.AT_ROUND_OF_32),
    ROUND_OF_16(CupEliminationPlace.AT_ROUND_OF_16),
    QUARTERFINALS(CupEliminationPlace.AT_QUARTERFINALS),
    SEMIFINALS(CupEliminationPlace.IN_SEMIFINALS),
    FINAL(CupEliminationPlace.IN_FINAL),
    NUMBERED_ROUND(CupEliminationPlace.AT_NUMBERED_ROUND);

    private final CupEliminationPlace eliminationPlace;

    CupRoundName(CupEliminationPlace eliminationPlace) {
        this.eliminationPlace = eliminationPlace;
    }

    public static CupRoundName forSurvivors(int survivors) {
        if (!isPowerOfTwo(survivors)) {
            return PRELIMINARY_ROUND;
        }
        return switch (survivors) {
            case 2 -> FINAL;
            case 4 -> SEMIFINALS;
            case 8 -> QUARTERFINALS;
            case 16 -> ROUND_OF_16;
            case 32 -> ROUND_OF_32;
            default -> NUMBERED_ROUND;
        };
    }

    public CupEliminationPlace eliminationPlace() {
        return eliminationPlace;
    }

    private static boolean isPowerOfTwo(int survivors) {
        return Integer.bitCount(survivors) == 1;
    }
}
