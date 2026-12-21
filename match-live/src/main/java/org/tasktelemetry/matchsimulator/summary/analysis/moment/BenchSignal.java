package org.tasktelemetry.matchsimulator.summary.analysis.moment;

import java.util.Objects;

public record BenchSignal(MomentKind kind, int raisedAtMinute) {

    public BenchSignal {
        Objects.requireNonNull(kind, "signal kind must not be null");
        if (raisedAtMinute < 0) {
            throw new IllegalArgumentException("signal raised at minute must not be negative, was "
                    + raisedAtMinute);
        }
    }
}
