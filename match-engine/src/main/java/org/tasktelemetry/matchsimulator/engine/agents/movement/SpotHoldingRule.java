package org.tasktelemetry.matchsimulator.engine.agents.movement;

import java.util.Objects;

import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.agents.pitch.PitchAgents;
import org.tasktelemetry.matchsimulator.engine.agents.pitch.PitchGeometry;
import org.tasktelemetry.matchsimulator.engine.config.agents.BlockConfig;
import org.tasktelemetry.matchsimulator.engine.team.Role;

public final class SpotHoldingRule {

    private final BlockConfig config;

    public SpotHoldingRule(BlockConfig config) {
        this.config = Objects.requireNonNull(config, "block configuration must not be null");
    }

    public void apply(PitchAgents agents, double ballX, double ballY, MatchSide possession) {
        for (PitchAgents.Agent agent : agents.all()) {
            boolean exempt = agent.isGoalkeeper() || agent.actsOnBall() || agent.isSprinting()
                    || isSupporting(agent, ballX, ballY, possession);
            if (!exempt) {
                holdOrReposition(agent);
            }
        }
    }

    private boolean isSupporting(PitchAgents.Agent agent, double ballX, double ballY, MatchSide possession) {
        double radius = config.holding().supportRadius();
        double squaredDistance = PitchGeometry.squaredDistance(agent.x(), agent.y(), ballX, ballY);
        return agent.side() == possession && squaredDistance <= radius * radius;
    }

    private void holdOrReposition(PitchAgents.Agent agent) {
        double distance = PitchGeometry.distance(agent.x(), agent.y(), agent.targetX(), agent.targetY());
        double threshold = thresholdFor(agent);
        boolean moving = distance > threshold;
        double speed = moving ? repositionSpeed(distance) : 0;
        agent.reposition(moving);
        agent.moveAtSpeed(speed);
    }

    private double thresholdFor(PitchAgents.Agent agent) {
        BlockConfig.Holding holding = config.holding();
        if (agent.isRepositioning()) {
            return holding.reachedSpotDistance();
        }
        return agent.sector() == Role.DEFENDER ? holding.defenderLeaveSpotDistance() : holding.leaveSpotDistance();
    }

    private double repositionSpeed(double distance) {
        BlockConfig.Placement placement = config.placement();
        boolean farBehind = distance > placement.recoveryDistance();
        return farBehind ? placement.recoverySpeed() : config.holding().repositionSpeed();
    }
}
