package org.tasktelemetry.matchsimulator.league.economy.negotiation;

public record Attachment(int playedPercent, int levelGapPercent) {

    private static final int MAX_PLAYED_PERCENT = 100;

    public Attachment {
        NegotiationValueUtility.requireInRange("played percent", playedPercent, 0, MAX_PLAYED_PERCENT);
    }
}
