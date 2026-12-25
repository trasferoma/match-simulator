package org.tasktelemetry.matchsimulator.engine.agents.decision;

import java.util.Objects;

import org.tasktelemetry.matchsimulator.engine.agents.pitch.PitchAgents;
import org.tasktelemetry.matchsimulator.engine.agents.pitch.PitchGeometry;
import org.tasktelemetry.matchsimulator.engine.config.agents.RestartConfig;

public final class FreeKickDecider {

    public enum FreeKickPlay {
        SHOT,
        CROSS,
        PASS
    }

    private final RestartConfig.FreeKick config;
    private final DecisionContext context;

    public FreeKickDecider(RestartConfig.FreeKick config, DecisionContext context) {
        this.config = Objects.requireNonNull(config, "free kick configuration must not be null");
        this.context = Objects.requireNonNull(context, "decision context must not be null");
    }

    public FreeKickPlay choose(PitchAgents.Agent taker) {
        PitchGeometry geometry = context.geometry();
        double toGoalLine = geometry.length() - geometry.depthOf(taker.side(), taker.x());
        double offCentre = Math.abs(taker.y() - geometry.centreY());
        if (toGoalLine > config.crossDistance()) {
            return FreeKickPlay.PASS;
        }
        boolean inRange = toGoalLine <= config.shootingDistance() && offCentre <= config.shootingWidth();
        if (inRange && context.random().occurs(config.directShare())) {
            return FreeKickPlay.SHOT;
        }
        return FreeKickPlay.CROSS;
    }
}
