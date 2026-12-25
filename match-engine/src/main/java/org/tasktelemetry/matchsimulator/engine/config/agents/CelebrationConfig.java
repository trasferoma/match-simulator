package org.tasktelemetry.matchsimulator.engine.config.agents;

import java.util.Objects;

public record CelebrationConfig(int steps, int reachSteps, int maxMates, double leaderPace, double edgeInset,
        double flagInset, double huddleRadius, double pileRadius, Circle circle, Conga conga, Aeroplane aeroplane) {

    public CelebrationConfig {
        Objects.requireNonNull(circle, "round dance layout must not be null");
        Objects.requireNonNull(conga, "conga line layout must not be null");
        Objects.requireNonNull(aeroplane, "aeroplane layout must not be null");
    }

    public record Circle(double depth, double radius, double speed) {
    }

    public record Conga(double spacing, double ahead) {
    }

    public record Aeroplane(double amplitude, int periodSteps, double advanceSpeed, int leadSteps,
            double fanDistance, double fanStagger, double fanSpread) {
    }

    public static CelebrationConfig defaults() {
        Circle circle = new Circle(11, 4, 3);
        Conga conga = new Conga(1.8, 8);
        Aeroplane aeroplane = new Aeroplane(6, 80, 2, 10, 4, 2, 2);
        return new CelebrationConfig(130, 70, 5, 0.75, 1, 4, 1.7, 1, circle, conga, aeroplane);
    }
}
