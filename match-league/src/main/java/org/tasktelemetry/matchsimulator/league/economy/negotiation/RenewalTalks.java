package org.tasktelemetry.matchsimulator.league.economy.negotiation;

import java.util.Objects;

public record RenewalTalks(
        NegotiationPhase phase,
        RenewalPrices prices,
        int remainingGapPermille,
        int patience,
        int startPatience,
        int breaks,
        int reopenAfterRounds,
        int lastYears) {

    public static final int FULL_GAP_PERMILLE = 1000;

    public RenewalTalks {
        Objects.requireNonNull(phase, "talks phase must not be null");
        Objects.requireNonNull(prices, "talks prices must not be null");
        NegotiationValueUtility.requireInRange("remaining gap permille", remainingGapPermille, 0,
                FULL_GAP_PERMILLE);
        NegotiationValueUtility.requirePositive("start patience", startPatience);
        NegotiationValueUtility.requireInRange("patience", patience, 0, startPatience);
        NegotiationValueUtility.requireNotNegative("breaks", breaks);
        NegotiationValueUtility.requireNotNegative("reopen after rounds", reopenAfterRounds);
        NegotiationValueUtility.requireContractYears("last years", lastYears);
        requirePhaseConsistentWithBreaks(phase, breaks, reopenAfterRounds);
    }

    public boolean isOpen() {
        return phase == NegotiationPhase.OPEN;
    }

    public RenewalTalks withPatience(int newPatience) {
        return new RenewalTalks(phase, prices, remainingGapPermille, newPatience, startPatience, breaks,
                reopenAfterRounds, lastYears);
    }

    public RenewalTalks withRemainingGap(int newRemainingGapPermille) {
        return new RenewalTalks(phase, prices, newRemainingGapPermille, patience, startPatience, breaks,
                reopenAfterRounds, lastYears);
    }

    public RenewalTalks withLastYears(int newLastYears) {
        return new RenewalTalks(phase, prices, remainingGapPermille, patience, startPatience, breaks,
                reopenAfterRounds, newLastYears);
    }

    public RenewalTalks broken(int reopenRound) {
        requirePhase(NegotiationPhase.OPEN, "broken");
        return new RenewalTalks(NegotiationPhase.BROKEN, prices, remainingGapPermille, 0, startPatience,
                breaks + 1, reopenRound, lastYears);
    }

    public RenewalTalks closed() {
        return new RenewalTalks(NegotiationPhase.CLOSED, prices, remainingGapPermille, patience, startPatience,
                breaks, reopenAfterRounds, lastYears);
    }

    public RenewalTalks reopened() {
        requirePhase(NegotiationPhase.BROKEN, "reopened");
        return new RenewalTalks(NegotiationPhase.OPEN, prices, FULL_GAP_PERMILLE, startPatience, startPatience,
                breaks, 0, lastYears);
    }

    private void requirePhase(NegotiationPhase expected, String operation) {
        if (phase != expected) {
            throw new IllegalStateException("talks can be " + operation + " only from " + expected
                    + ", found " + phase);
        }
    }

    private static void requirePhaseConsistentWithBreaks(NegotiationPhase phase, int breaks,
            int reopenAfterRounds) {
        if (phase == NegotiationPhase.BROKEN) {
            requireBrokenTalks(breaks, reopenAfterRounds);
        }
        if (phase == NegotiationPhase.CLOSED) {
            requireAtLeastOneBreak("closed", breaks);
        }
    }

    private static void requireBrokenTalks(int breaks, int reopenAfterRounds) {
        requireAtLeastOneBreak("broken", breaks);
        if (reopenAfterRounds <= 0) {
            throw new IllegalArgumentException("broken talks must have a positive reopen round, found "
                    + reopenAfterRounds);
        }
    }

    private static void requireAtLeastOneBreak(String phaseName, int breaks) {
        if (breaks < 1) {
            throw new IllegalArgumentException(phaseName + " talks must have at least one break, found "
                    + breaks);
        }
    }
}
