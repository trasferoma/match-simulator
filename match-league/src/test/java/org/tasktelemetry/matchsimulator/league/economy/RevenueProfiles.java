package org.tasktelemetry.matchsimulator.league.economy;

import java.util.List;

final class RevenueProfiles {

    private int positionMaxPercent;
    private double streakPercentPerWin;
    private int streakMaxPercent;
    private int rivalryPercent;
    private int totalCapPercent = 40;
    private int rivalryRounds = 6;
    private int rivalryZoneExtraPositions;
    private int rivalryPointsGap;

    private RevenueProfiles() {
    }

    static RevenueProfiles neutral() {
        return new RevenueProfiles();
    }

    static RevenueProfile defaults() {
        return new RevenueProfile(List.of(330, 130, 50), 15, 2.5, 10, 20, 40, 6, 2, 3);
    }

    RevenueProfiles withPosition(int maxPercent) {
        this.positionMaxPercent = maxPercent;
        return this;
    }

    RevenueProfiles withStreak(double percentPerWin, int maxPercent) {
        this.streakPercentPerWin = percentPerWin;
        this.streakMaxPercent = maxPercent;
        return this;
    }

    RevenueProfiles withRivalry(int percent, int rounds, int extraZonePositions, int pointsGap) {
        this.rivalryPercent = percent;
        this.rivalryRounds = rounds;
        this.rivalryZoneExtraPositions = extraZonePositions;
        this.rivalryPointsGap = pointsGap;
        return this;
    }

    RevenueProfiles withTotalCap(int capPercent) {
        this.totalCapPercent = capPercent;
        return this;
    }

    RevenueProfile build() {
        RevenueProfile defaults = RevenueProfiles.defaults();
        return new RevenueProfile(defaults.baseGateBySeriesRank(), positionMaxPercent, streakPercentPerWin,
                streakMaxPercent, rivalryPercent, totalCapPercent, rivalryRounds, rivalryZoneExtraPositions,
                rivalryPointsGap);
    }
}
