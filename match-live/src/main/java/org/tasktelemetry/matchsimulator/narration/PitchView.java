package org.tasktelemetry.matchsimulator.narration;

import java.util.Objects;

import org.tasktelemetry.matchsimulator.engine.event.MatchTime;
import org.tasktelemetry.matchsimulator.engine.pitch.ZoneRole;
import org.tasktelemetry.matchsimulator.engine.state.Score;

public record PitchView(int column, BallMark ball, Score score, boolean inShootout, Score shootoutScore,
        MatchSetups setups, MatchTime time) {

    public static final int COLUMN_COUNT = ZoneRole.values().length;

    public PitchView {
        if (column < 0 || column >= COLUMN_COUNT) {
            throw new IllegalArgumentException("column must be between 0 and " + (COLUMN_COUNT - 1) + ", was "
                    + column);
        }
        Objects.requireNonNull(ball, "ball must not be null");
        Objects.requireNonNull(score, "score must not be null");
        Objects.requireNonNull(shootoutScore, "shootout score must not be null");
        if (!inShootout && !shootoutScore.equals(Score.goalless())) {
            throw new IllegalArgumentException("a view outside the shootout must carry a goalless shootout score, was "
                    + shootoutScore);
        }
        Objects.requireNonNull(setups, "setups must not be null");
        Objects.requireNonNull(time, "time must not be null");
    }

    public PitchView(int column, BallMark ball, Score score, MatchSetups setups, MatchTime time) {
        this(column, ball, score, false, Score.goalless(), setups, time);
    }

    public PitchView withShootoutScore(Score seriesScore) {
        return new PitchView(column, ball, score, true, seriesScore, setups, time);
    }
}
