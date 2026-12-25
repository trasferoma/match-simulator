package org.tasktelemetry.matchsimulator.engine.agents.ball;

import java.util.Objects;
import java.util.Optional;

import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.agents.pitch.PitchGeometry;
import org.tasktelemetry.matchsimulator.engine.config.agents.RestartConfig;

public final class OutOfPlayRule {

    public enum RestartKind {
        KICK_OFF,
        KICK_OFF_AFTER_GOAL,
        THROW_IN,
        GOAL_KICK,
        CORNER,
        OFFSIDE_FREE_KICK,
        FREE_KICK,
        PENALTY
    }

    public record Restart(RestartKind kind, MatchSide side, double x, double y) {

        public Restart {
            Objects.requireNonNull(kind, "restart kind must not be null");
            Objects.requireNonNull(side, "restarting side must not be null");
        }
    }

    private final PitchGeometry geometry;
    private final RestartConfig.Spots config;

    public OutOfPlayRule(PitchGeometry geometry, RestartConfig.Spots config) {
        this.geometry = geometry;
        this.config = config;
    }

    public Optional<Restart> restartFor(double x, double y, MatchSide lastTouch) {
        if (x < 0 || x > geometry.length()) {
            Restart behind = behindTheGoalLine(x, y, lastTouch);
            return Optional.of(behind);
        }
        if (y < 0 || y > geometry.width()) {
            Restart throwIn = overTheTouchline(x, y, lastTouch);
            return Optional.of(throwIn);
        }
        return Optional.empty();
    }

    public Restart cornerFor(MatchSide attacking, double y) {
        MatchSide defending = attacking.opposite();
        double inset = config.lineInset();
        double cornerX = geometry.xAtDepth(defending, inset);
        double cornerY = y < geometry.centreY() ? inset : geometry.width() - inset;
        return new Restart(RestartKind.CORNER, attacking, cornerX, cornerY);
    }

    private Restart behindTheGoalLine(double x, double y, MatchSide lastTouch) {
        MatchSide defending = x < 0 ? MatchSide.HOME : MatchSide.AWAY;
        if (lastTouch == defending) {
            MatchSide attacking = defending.opposite();
            return cornerFor(attacking, y);
        }
        double spotX = geometry.xAtDepth(defending, config.goalKickDepth());
        double spotY = goalKickSide(defending, y);
        return new Restart(RestartKind.GOAL_KICK, defending, spotX, spotY);
    }

    private double goalKickSide(MatchSide defending, double exitY) {
        double offCentre = config.goalKickOffCentre();
        double centreY = geometry.centreY();
        if (exitY == centreY) {
            return centreY + geometry.forward(defending, offCentre);
        }
        return exitY < centreY ? centreY - offCentre : centreY + offCentre;
    }

    private Restart overTheTouchline(double x, double y, MatchSide lastTouch) {
        double inset = config.lineInset();
        double spotX = PitchGeometry.clamp(x, inset, geometry.length() - inset);
        double spotY = PitchGeometry.clamp(y, 0, geometry.width());
        MatchSide thrower = lastTouch.opposite();
        return new Restart(RestartKind.THROW_IN, thrower, spotX, spotY);
    }
}
