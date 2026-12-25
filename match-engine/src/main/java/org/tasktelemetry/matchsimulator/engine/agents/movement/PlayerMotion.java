package org.tasktelemetry.matchsimulator.engine.agents.movement;

import java.util.Objects;

import org.tasktelemetry.matchsimulator.engine.agents.pitch.PitchAgents;
import org.tasktelemetry.matchsimulator.engine.agents.pitch.PitchGeometry;
import org.tasktelemetry.matchsimulator.engine.config.agents.MovementConfig;
import org.tasktelemetry.matchsimulator.engine.team.PlayerAttributes;

public final class PlayerMotion {

    private final MovementConfig config;
    private final PitchGeometry geometry;
    private final double stepSeconds;

    public PlayerMotion(MovementConfig config, PitchGeometry geometry, double stepSeconds) {
        this.config = Objects.requireNonNull(config, "movement configuration must not be null");
        this.geometry = Objects.requireNonNull(geometry, "pitch geometry must not be null");
        this.stepSeconds = stepSeconds;
    }

    public double topSpeed(PitchAgents.Agent agent) {
        double paceShare = agent.pace() / PlayerAttributes.MAX_VALUE;
        return config.baseTopSpeed() + config.paceTopSpeedRange() * paceShare;
    }

    public void advance(PitchAgents.Agent agent) {
        double acceleration = accelerationOf(agent);
        double alongX = agent.targetX() - agent.x();
        double alongY = agent.targetY() - agent.y();
        double distance = Math.sqrt(alongX * alongX + alongY * alongY);
        double speed = wantedSpeed(agent, acceleration, distance);
        double scale = distance > 0 ? speed / distance : 0;
        accelerate(agent, acceleration, alongX * scale, alongY * scale);
    }

    private double accelerationOf(PitchAgents.Agent agent) {
        double paceShare = agent.pace() / PlayerAttributes.MAX_VALUE;
        return config.baseAcceleration() + config.paceAccelerationRange() * paceShare;
    }

    private double wantedSpeed(PitchAgents.Agent agent, double acceleration, double distance) {
        double available = topSpeed(agent);
        double asked = Math.min(agent.targetSpeed(), available);
        double braking = brakingSpeed(acceleration, distance);
        return Math.min(asked, braking);
    }

    private double brakingSpeed(double acceleration, double distance) {
        double stepChange = acceleration * stepSeconds;
        return Math.sqrt(stepChange * stepChange + 2 * acceleration * distance) - stepChange;
    }

    private void accelerate(PitchAgents.Agent agent, double acceleration, double desiredX, double desiredY) {
        double changeX = desiredX - agent.velocityX();
        double changeY = desiredY - agent.velocityY();
        double change = Math.sqrt(changeX * changeX + changeY * changeY);
        double limit = acceleration * stepSeconds;
        double scale = change > limit ? limit / change : 1;
        double velocityX = agent.velocityX() + changeX * scale;
        double velocityY = agent.velocityY() + changeY * scale;
        move(agent, velocityX, velocityY);
    }

    private void move(PitchAgents.Agent agent, double velocityX, double velocityY) {
        double margin = config.outOfPitchMargin();
        double x = PitchGeometry.clamp(agent.x() + velocityX * stepSeconds, -margin, geometry.length() + margin);
        double y = PitchGeometry.clamp(agent.y() + velocityY * stepSeconds, -margin, geometry.width() + margin);
        agent.moveTo(x, y, velocityX, velocityY);
    }
}
