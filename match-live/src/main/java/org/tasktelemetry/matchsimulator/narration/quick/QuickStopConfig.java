package org.tasktelemetry.matchsimulator.narration.quick;

import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;

public record QuickStopConfig(Set<QuickStopReason> reasonsAlsoForTheOpponent) {

    public QuickStopConfig {
        Objects.requireNonNull(reasonsAlsoForTheOpponent, "reasons also for the opponent must not be null");
        reasonsAlsoForTheOpponent = Set.copyOf(reasonsAlsoForTheOpponent);
    }

    public static QuickStopConfig defaults() {
        Set<QuickStopReason> reasons = EnumSet.of(QuickStopReason.GOAL, QuickStopReason.SENT_OFF);
        return new QuickStopConfig(reasons);
    }

    public boolean stopsAlsoForTheOpponent(QuickStopReason reason) {
        return reasonsAlsoForTheOpponent.contains(reason);
    }
}
