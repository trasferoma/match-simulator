package org.tasktelemetry.matchsimulator.league.economy;

import java.util.Objects;

public record DemandMotive(DemandReason reason, int percent) {

    public DemandMotive {
        Objects.requireNonNull(reason, "demand motive reason must not be null");
        requireNonZeroPercent(percent);
    }

    private static void requireNonZeroPercent(int percent) {
        if (percent == 0) {
            throw new IllegalArgumentException("a demand motive must not be zero");
        }
    }
}
