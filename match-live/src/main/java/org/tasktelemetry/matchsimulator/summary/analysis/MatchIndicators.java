package org.tasktelemetry.matchsimulator.summary.analysis;

import java.util.Objects;

import org.tasktelemetry.matchsimulator.engine.MatchSide;

public record MatchIndicators(SideIndicators home, SideIndicators away) {

    public MatchIndicators {
        Objects.requireNonNull(home, "home indicators must not be null");
        Objects.requireNonNull(away, "away indicators must not be null");
    }

    public SideIndicators of(MatchSide side) {
        return switch (side) {
            case HOME -> home;
            case AWAY -> away;
        };
    }
}
