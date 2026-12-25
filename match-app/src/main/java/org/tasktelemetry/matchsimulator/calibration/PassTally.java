package org.tasktelemetry.matchsimulator.calibration;

import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.event.EventType;
import org.tasktelemetry.matchsimulator.engine.event.MatchEvent;

public record PassTally(int completed, int attempted) {

    private static final Set<EventType> ATTEMPT_TYPES = EnumSet.of(EventType.PASS_COMPLETED,
            EventType.INTERCEPTION, EventType.PASS_OUT_OF_PLAY, EventType.OFFSIDE, EventType.CROSS_COMPLETED,
            EventType.CROSS_FAILED, EventType.CROSS_DEFLECTED_TO_CORNER);
    private static final Set<EventType> ARRIVAL_TYPES = EnumSet.of(EventType.PASS_COMPLETED,
            EventType.CROSS_COMPLETED);

    public PassTally {
        boolean consistent = completed >= 0 && completed <= attempted;
        if (!consistent) {
            throw new IllegalArgumentException("completed passes must be between 0 and the attempted ones, were "
                    + completed + " of " + attempted);
        }
    }

    public static PassTally of(List<MatchEvent> events, MatchSide side) {
        Objects.requireNonNull(events, "events must not be null");
        Objects.requireNonNull(side, "side must not be null");
        int arrivals = count(events, side, ARRIVAL_TYPES);
        Set<EventType> clearanceType = EnumSet.of(EventType.CLEARANCE);
        int clearedCrosses = count(events, side, clearanceType);
        int attempted = count(events, side, ATTEMPT_TYPES);
        return new PassTally(arrivals - clearedCrosses, attempted);
    }

    public PassTally plus(PassTally other) {
        return new PassTally(completed + other.completed, attempted + other.attempted);
    }

    public double completionShare() {
        if (attempted == 0) {
            return 0;
        }
        return (double) completed / attempted;
    }

    private static int count(List<MatchEvent> events, MatchSide side, Set<EventType> types) {
        return (int) events.stream()
                .filter(event -> event.side() == side)
                .filter(event -> types.contains(event.type()))
                .count();
    }
}
