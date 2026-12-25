package org.tasktelemetry.matchsimulator.engine.config.agents;

public record EnergyConfig(double costPerMetre, double costPerMetrePerSpeed, int settleSteps) {

    public EnergyConfig {
        if (costPerMetre <= 0) {
            throw new IllegalArgumentException("energy cost per metre must be positive, was " + costPerMetre);
        }
        if (costPerMetrePerSpeed < 0) {
            throw new IllegalArgumentException("energy cost of speed must not be negative, was "
                    + costPerMetrePerSpeed);
        }
        if (settleSteps < 1) {
            throw new IllegalArgumentException("settle steps must be at least 1, was " + settleSteps);
        }
    }

    public static EnergyConfig defaults() {
        double costPerMetre = 0.003;
        double costPerMetrePerSpeed = 0.00075;
        int settleSteps = 300;
        return new EnergyConfig(costPerMetre, costPerMetrePerSpeed, settleSteps);
    }
}
