package org.tasktelemetry.matchsimulator.league.economy;

public record DemandProfile(
        int tolerancePercent,
        int marginPercent,
        int maxCutPercent,
        int motiveCapPercent,
        int risingTalentMaxAge,
        int risingTalentMinGrowth,
        int risingTalentMaxPercent,
        int winnerPercent,
        int podiumPercent,
        int longDealMatureAge,
        int longDealDiscountPercentPerYear,
        int veteranAge,
        int veteranPercent) {

    private static final int PERCENT_LIMIT = 99;

    public DemandProfile {
        ProfileValueUtility.requireNotNegative("tolerance percent", tolerancePercent);
        ProfileValueUtility.requireNotNegative("margin percent", marginPercent);
        ProfileValueUtility.requireNotNegative("max cut percent", maxCutPercent);
        ProfileValueUtility.requireAtMost("max cut percent", maxCutPercent, PERCENT_LIMIT);
        ProfileValueUtility.requirePositive("motive cap percent", motiveCapPercent);
        ProfileValueUtility.requireAtMost("motive cap percent", motiveCapPercent, PERCENT_LIMIT);
        ProfileValueUtility.requirePositive("rising talent max age", risingTalentMaxAge);
        ProfileValueUtility.requireNotNegative("rising talent min growth", risingTalentMinGrowth);
        ProfileValueUtility.requirePositive("rising talent max percent", risingTalentMaxPercent);
        ProfileValueUtility.requirePositive("winner percent", winnerPercent);
        ProfileValueUtility.requirePositive("podium percent", podiumPercent);
        ProfileValueUtility.requirePositive("long deal mature age", longDealMatureAge);
        ProfileValueUtility.requirePositive("long deal discount percent per year", longDealDiscountPercentPerYear);
        ProfileValueUtility.requirePositive("veteran age", veteranAge);
        ProfileValueUtility.requirePositive("veteran percent", veteranPercent);
    }
}
