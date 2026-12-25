package org.tasktelemetry.matchsimulator.engine.agents.movement;

import java.util.Objects;

import org.tasktelemetry.matchsimulator.engine.agents.pitch.PitchAgents;
import org.tasktelemetry.matchsimulator.engine.agents.pitch.PitchGeometry;
import org.tasktelemetry.matchsimulator.engine.agents.tactics.GamePlan;
import org.tasktelemetry.matchsimulator.engine.agents.tactics.SidePlans;
import org.tasktelemetry.matchsimulator.engine.config.agents.MovementConfig;

public final class OffBallPacer {

    private final MovementConfig config;
    private final SidePlans plans;

    public OffBallPacer(MovementConfig config, SidePlans plans) {
        this.config = Objects.requireNonNull(config, "movement configuration must not be null");
        this.plans = Objects.requireNonNull(plans, "side plans must not be null");
    }

    public void apply(PitchAgents agents, double ballX, double ballY) {
        for (PitchAgents.Agent agent : agents.all()) {
            if (isAwayFromTheBall(agent, ballX, ballY)) {
                easeOff(agent);
            }
        }
    }

    private boolean isAwayFromTheBall(PitchAgents.Agent agent, double ballX, double ballY) {
        if (agent.isGoalkeeper() || agent.actsOnBall()) {
            return false;
        }
        double far = config.farFromBallMetres();
        double squaredDistance = PitchGeometry.squaredDistance(agent.x(), agent.y(), ballX, ballY);
        return squaredDistance > far * far;
    }

    private void easeOff(PitchAgents.Agent agent) {
        GamePlan.Exertion exertion = plans.planOf(agent.side()).exertion();
        double eased = agent.targetSpeed() * exertion.offBallSpeedShare();
        agent.moveAtSpeed(eased);
    }
}
