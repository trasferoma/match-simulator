package org.tasktelemetry.matchsimulator.league.economy.negotiation;

public record ReopeningProfile(int waitRounds, int risePercentPerBreak, int maxBreaks) {

    public ReopeningProfile {
        NegotiationValueUtility.requirePositive("wait rounds", waitRounds);
        NegotiationValueUtility.requirePositive("rise percent per break", risePercentPerBreak);
        NegotiationValueUtility.requireNotNegative("max breaks", maxBreaks);
    }
}
