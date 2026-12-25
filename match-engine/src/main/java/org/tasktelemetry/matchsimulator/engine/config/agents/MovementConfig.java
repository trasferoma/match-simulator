package org.tasktelemetry.matchsimulator.engine.config.agents;

public record MovementConfig(
        double baseTopSpeed,
        double paceTopSpeedRange,
        double baseAcceleration,
        double paceAccelerationRange,
        double outOfPitchMargin,
        double tieToleranceMetres,
        double farFromBallMetres) {

    public static MovementConfig defaults() {
        return new MovementConfig(5.8, 3.6, 1.5, 3.2, 3, 0.000001, 15);
    }
}
