package org.tasktelemetry.matchsimulator.calibration;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.event.BallPosition;
import org.tasktelemetry.matchsimulator.engine.event.EventDetail;
import org.tasktelemetry.matchsimulator.engine.event.EventType;
import org.tasktelemetry.matchsimulator.engine.event.MatchEvent;
import org.tasktelemetry.matchsimulator.engine.event.MatchTime;
import org.tasktelemetry.matchsimulator.engine.event.Participants;
import org.tasktelemetry.matchsimulator.engine.pitch.ZoneRole;
import org.tasktelemetry.matchsimulator.engine.state.MatchPeriod;
import org.tasktelemetry.matchsimulator.engine.state.PlayPhase;

public final class BenchEvents {

    private BenchEvents() {
    }

    public static MatchEvent event(EventType type, MatchSide side, PlayPhase phase) {
        MatchTime time = new MatchTime(MatchPeriod.FIRST_HALF, 1);
        BallPosition ball = new BallPosition(side, ZoneRole.MIDFIELD);
        Participants nobody = Participants.nobody();
        EventDetail noDetail = EventDetail.none();
        return new MatchEvent(1, time, type, side, ZoneRole.MIDFIELD, ball, phase, nobody, 1, noDetail);
    }

    public static List<MatchEvent> repeated(int times, EventType type, MatchSide side) {
        MatchEvent event = event(type, side, PlayPhase.BUILD_UP);
        return Collections.nCopies(times, event);
    }

    public static List<MatchEvent> inOpenPlay(MatchSide side, EventType... types) {
        List<MatchEvent> events = new ArrayList<>();
        for (EventType type : types) {
            MatchEvent event = event(type, side, PlayPhase.BUILD_UP);
            events.add(event);
        }
        return events;
    }
}
