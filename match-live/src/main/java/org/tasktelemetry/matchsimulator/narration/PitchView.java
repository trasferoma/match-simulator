package org.tasktelemetry.matchsimulator.narration;

import java.util.Objects;

import org.tasktelemetry.matchsimulator.engine.event.MatchTime;
import org.tasktelemetry.matchsimulator.engine.pitch.ZoneRole;
import org.tasktelemetry.matchsimulator.engine.state.Score;

public record PitchView(int column, BallMark ball, Score score, MatchSetups setups, MatchTime time) {

    public static final int COLUMN_COUNT = ZoneRole.values().length;

    public PitchView {
        if (column < 0 || column >= COLUMN_COUNT) {
            throw new IllegalArgumentException("column must be between 0 and " + (COLUMN_COUNT - 1) + ", was "
                    + column);
        }
        Objects.requireNonNull(ball, "ball must not be null");
        Objects.requireNonNull(score, "score must not be null");
        Objects.requireNonNull(setups, "setups must not be null");
        Objects.requireNonNull(time, "time must not be null");
    }
}
