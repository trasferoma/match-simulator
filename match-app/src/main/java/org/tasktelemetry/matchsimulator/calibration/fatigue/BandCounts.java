package org.tasktelemetry.matchsimulator.calibration.fatigue;

import java.util.List;

import org.tasktelemetry.matchsimulator.engine.event.FatigueBand;

public record BandCounts(int fresh, int tired, int exhausted) {

    public static BandCounts none() {
        return new BandCounts(0, 0, 0);
    }

    public static BandCounts of(List<FatigueBand> bands) {
        int fresh = occurrencesOf(bands, FatigueBand.FRESH);
        int tired = occurrencesOf(bands, FatigueBand.TIRED);
        int exhausted = occurrencesOf(bands, FatigueBand.EXHAUSTED);
        return new BandCounts(fresh, tired, exhausted);
    }

    public BandCounts plus(BandCounts other) {
        return new BandCounts(fresh + other.fresh, tired + other.tired, exhausted + other.exhausted);
    }

    public int total() {
        return fresh + tired + exhausted;
    }

    public double shareOf(FatigueBand band) {
        if (total() == 0) {
            return 0.0;
        }
        return (double) countOf(band) / total();
    }

    public int countOf(FatigueBand band) {
        return switch (band) {
            case FRESH -> fresh;
            case TIRED -> tired;
            case EXHAUSTED -> exhausted;
        };
    }

    private static int occurrencesOf(List<FatigueBand> bands, FatigueBand band) {
        return (int) bands.stream()
                .filter(candidate -> candidate == band)
                .count();
    }
}
