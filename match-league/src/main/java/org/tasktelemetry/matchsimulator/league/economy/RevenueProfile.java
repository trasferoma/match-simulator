package org.tasktelemetry.matchsimulator.league.economy;

import java.util.List;
import java.util.Objects;

public record RevenueProfile(
        List<Integer> baseGateBySeriesRank,
        int positionMaxPercent,
        double streakPercentPerWin,
        int streakMaxPercent,
        int rivalryPercent,
        int totalCapPercent,
        int rivalryRounds,
        int rivalryZoneExtraPositions,
        int rivalryPointsGap) {

    public RevenueProfile {
        Objects.requireNonNull(baseGateBySeriesRank, "base gate by series rank must not be null");
        baseGateBySeriesRank = ProfileValueUtility.positiveListCopy("base gate", baseGateBySeriesRank);
        ProfileValueUtility.requireNotNegative("position max percent", positionMaxPercent);
        ProfileValueUtility.requireNotNegative("streak percent per win", streakPercentPerWin);
        ProfileValueUtility.requireNotNegative("streak max percent", streakMaxPercent);
        ProfileValueUtility.requireNotNegative("rivalry percent", rivalryPercent);
        ProfileValueUtility.requirePositive("total cap percent", totalCapPercent);
        ProfileValueUtility.requirePositive("rivalry rounds", rivalryRounds);
        ProfileValueUtility.requireNotNegative("rivalry zone extra positions", rivalryZoneExtraPositions);
        ProfileValueUtility.requireNotNegative("rivalry points gap", rivalryPointsGap);
    }

    public int baseGateOf(int seriesRank) {
        return ProfileValueUtility.valueOfSeries(baseGateBySeriesRank, seriesRank);
    }
}
