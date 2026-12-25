package org.tasktelemetry.matchsimulator.engine.motion;

import java.util.List;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.state.MatchPeriod;

public record MotionFrame(
        MatchPeriod period,
        double periodSeconds,
        MatchSide possession,
        boolean stopped,
        List<PlayerSpot> players,
        BallSpot ball) {

    public MotionFrame {
        Objects.requireNonNull(period, "frame period must not be null");
        Objects.requireNonNull(possession, "frame possession must not be null");
        Objects.requireNonNull(ball, "frame ball must not be null");
        players = List.copyOf(players);
    }
}
