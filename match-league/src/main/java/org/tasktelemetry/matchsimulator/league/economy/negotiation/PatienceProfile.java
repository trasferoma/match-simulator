package org.tasktelemetry.matchsimulator.league.economy.negotiation;

public record PatienceProfile(
        int startPatience,
        int attachedBonus,
        int outgrownPenalty,
        int bonusThresholdPoints,
        int impatientAt,
        int tiredAt) {

    public PatienceProfile {
        NegotiationValueUtility.requirePositive("start patience", startPatience);
        NegotiationValueUtility.requirePositive("attached bonus", attachedBonus);
        NegotiationValueUtility.requirePositive("outgrown penalty", outgrownPenalty);
        NegotiationValueUtility.requirePositive("bonus threshold points", bonusThresholdPoints);
        NegotiationValueUtility.requirePositive("tired at", tiredAt);
        requireTiredBelowImpatient(tiredAt, impatientAt);
    }

    private static void requireTiredBelowImpatient(int tiredAt, int impatientAt) {
        if (impatientAt <= tiredAt) {
            throw new IllegalArgumentException("impatient at must be above tired at " + tiredAt
                    + ", found " + impatientAt);
        }
    }
}
