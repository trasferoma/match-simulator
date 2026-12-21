package org.tasktelemetry.matchsimulator.summary.analysis.moment;

import java.util.Objects;

public record KindThresholds(MomentThresholds firstHalf, MomentThresholds recent) {

    public KindThresholds {
        Objects.requireNonNull(firstHalf, "first half thresholds must not be null");
        Objects.requireNonNull(recent, "recent thresholds must not be null");
    }
}
