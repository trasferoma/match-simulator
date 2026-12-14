package org.tasktelemetry.matchsimulator.calibration.league;

public record DriftCount(int redDriftClubs, int surplusGrowthClubs) {

    public static DriftCount none() {
        return new DriftCount(0, 0);
    }
}
