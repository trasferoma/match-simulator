package org.tasktelemetry.matchsimulator.calibration.fatigue;

public record FatigueBenchConfig(int seasons, long baseSeed) {

    public FatigueBenchConfig {
        if (seasons < 1) {
            throw new IllegalArgumentException("seasons must be at least 1, was " + seasons);
        }
    }

    public static FatigueBenchConfig defaults() {
        int seasons = 3;
        long baseSeed = 42L;
        return new FatigueBenchConfig(seasons, baseSeed);
    }
}
