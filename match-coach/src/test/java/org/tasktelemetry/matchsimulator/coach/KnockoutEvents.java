package org.tasktelemetry.matchsimulator.coach;

import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.event.BallPosition;
import org.tasktelemetry.matchsimulator.engine.event.EventDetail;
import org.tasktelemetry.matchsimulator.engine.event.EventType;
import org.tasktelemetry.matchsimulator.engine.event.MatchEvent;
import org.tasktelemetry.matchsimulator.engine.event.MatchTime;
import org.tasktelemetry.matchsimulator.engine.event.Participants;
import org.tasktelemetry.matchsimulator.engine.knockout.ShootoutKickOutcome;
import org.tasktelemetry.matchsimulator.engine.pitch.ZoneRole;
import org.tasktelemetry.matchsimulator.engine.state.MatchPeriod;
import org.tasktelemetry.matchsimulator.engine.state.PlayPhase;

public final class KnockoutEvents {

    private int nextOrder = 1;

    public static MatchTime extraTimeFirstHalfAt(int minuteIntoTheHalf, int second) {
        int seconds = minuteIntoTheHalf * MatchPeriod.SECONDS_PER_MINUTE + second;
        return new MatchTime(MatchPeriod.EXTRA_TIME_FIRST_HALF, seconds);
    }

    public static MatchTime extraTimeSecondHalfAt(int minuteIntoTheHalf, int second) {
        int seconds = minuteIntoTheHalf * MatchPeriod.SECONDS_PER_MINUTE + second;
        return new MatchTime(MatchPeriod.EXTRA_TIME_SECOND_HALF, seconds);
    }

    public MatchEvent plain(EventType type, MatchTime time) {
        return build(type, MatchSide.HOME, time, EventDetail.none());
    }

    public MatchEvent regulationTimeEnd() {
        return plain(EventType.REGULATION_TIME_END, new MatchTime(MatchPeriod.SECOND_HALF,
                MatchPeriod.REGULATION_SECONDS));
    }

    public MatchEvent extraTimeFirstHalfEnd() {
        return plain(EventType.EXTRA_TIME_FIRST_HALF_END, new MatchTime(MatchPeriod.EXTRA_TIME_FIRST_HALF,
                MatchPeriod.EXTRA_TIME_SECONDS));
    }

    public MatchEvent extraTimeEnd() {
        return plain(EventType.EXTRA_TIME_END, new MatchTime(MatchPeriod.EXTRA_TIME_SECOND_HALF,
                MatchPeriod.EXTRA_TIME_SECONDS));
    }

    public MatchEvent shootoutStart() {
        return plain(EventType.SHOOTOUT_START, new MatchTime(MatchPeriod.EXTRA_TIME_SECOND_HALF,
                MatchPeriod.EXTRA_TIME_SECONDS));
    }

    public MatchEvent shootoutKick(MatchSide side, ShootoutKickOutcome outcome, int homeScore, int awayScore,
            int kickNumber) {
        EventDetail detail = EventDetail.shootoutKick(outcome, homeScore, awayScore, kickNumber);
        MatchTime time = new MatchTime(MatchPeriod.EXTRA_TIME_SECOND_HALF, MatchPeriod.EXTRA_TIME_SECONDS);
        return build(EventType.SHOOTOUT_KICK, side, time, detail);
    }

    public MatchEvent matchEndAfterTheShootout() {
        return plain(EventType.MATCH_END, new MatchTime(MatchPeriod.EXTRA_TIME_SECOND_HALF,
                MatchPeriod.EXTRA_TIME_SECONDS));
    }

    private MatchEvent build(EventType type, MatchSide side, MatchTime time, EventDetail detail) {
        BallPosition ball = new BallPosition(side, ZoneRole.MIDFIELD);
        MatchEvent event = new MatchEvent(nextOrder, time, type, side, ZoneRole.MIDFIELD, ball, PlayPhase.BUILD_UP,
                Participants.nobody(), 0, detail);
        nextOrder++;
        return event;
    }
}
