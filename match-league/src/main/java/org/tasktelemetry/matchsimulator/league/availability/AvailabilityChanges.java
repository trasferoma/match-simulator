package org.tasktelemetry.matchsimulator.league.availability;

import java.util.List;
import java.util.Objects;

public record AvailabilityChanges(
        List<ReturningPlayer> returning,
        List<NewAbsence> newlyInjured,
        List<NewAbsence> newlySuspended) {

    public AvailabilityChanges {
        Objects.requireNonNull(returning, "returning players must not be null");
        Objects.requireNonNull(newlyInjured, "newly injured players must not be null");
        Objects.requireNonNull(newlySuspended, "newly suspended players must not be null");
        returning = List.copyOf(returning);
        newlyInjured = List.copyOf(newlyInjured);
        newlySuspended = List.copyOf(newlySuspended);
    }

    public boolean isEmpty() {
        return returning.isEmpty() && newlyInjured.isEmpty() && newlySuspended.isEmpty();
    }
}
