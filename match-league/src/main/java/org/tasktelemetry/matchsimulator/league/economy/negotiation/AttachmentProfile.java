package org.tasktelemetry.matchsimulator.league.economy.negotiation;

public record AttachmentProfile(
        int neutralPlayedPercent,
        int playedMaxPoints,
        int comfortableLevelGapPercent,
        int outgrownLevelGapPercent,
        int levelMaxPoints,
        int minutesPerRound) {

    private static final int FULL_PERCENT = 100;

    public AttachmentProfile {
        NegotiationValueUtility.requireInRange("neutral played percent", neutralPlayedPercent, 1,
                FULL_PERCENT - 1);
        NegotiationValueUtility.requirePositive("played max points", playedMaxPoints);
        NegotiationValueUtility.requirePositive("comfortable level gap percent", comfortableLevelGapPercent);
        requireOutgrownAboveComfortable(comfortableLevelGapPercent, outgrownLevelGapPercent);
        NegotiationValueUtility.requirePositive("level max points", levelMaxPoints);
        NegotiationValueUtility.requirePositive("minutes per round", minutesPerRound);
    }

    private static void requireOutgrownAboveComfortable(int comfortableLevelGapPercent,
            int outgrownLevelGapPercent) {
        if (outgrownLevelGapPercent <= comfortableLevelGapPercent) {
            throw new IllegalArgumentException("outgrown level gap percent must be above the comfortable one "
                    + comfortableLevelGapPercent + ", found " + outgrownLevelGapPercent);
        }
    }
}
