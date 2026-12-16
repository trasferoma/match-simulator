package org.tasktelemetry.matchsimulator.calibration.fatigue;

import java.util.List;

public record FatigueExposure(int players, int tired, int exhausted) {

    public static FatigueExposure of(List<PlayerFatigueHistory> histories) {
        int players = histories.size();
        int tired = (int) histories.stream()
                .filter(PlayerFatigueHistory::wasTired)
                .count();
        int exhausted = (int) histories.stream()
                .filter(PlayerFatigueHistory::wasExhausted)
                .count();
        return new FatigueExposure(players, tired, exhausted);
    }

    public double tiredShare() {
        return shareOf(tired);
    }

    public double exhaustedShare() {
        return shareOf(exhausted);
    }

    private double shareOf(int count) {
        if (players == 0) {
            return 0.0;
        }
        return (double) count / players;
    }
}
