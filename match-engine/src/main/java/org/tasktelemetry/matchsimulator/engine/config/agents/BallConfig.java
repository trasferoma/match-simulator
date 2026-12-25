package org.tasktelemetry.matchsimulator.engine.config.agents;

import java.util.Objects;

public record BallConfig(Flight flight, Control control, Aerial aerial, Recording recording) {

    public BallConfig {
        Objects.requireNonNull(flight, "ball flight configuration must not be null");
        Objects.requireNonNull(control, "ball control configuration must not be null");
        Objects.requireNonNull(aerial, "aerial contest configuration must not be null");
        Objects.requireNonNull(recording, "recording configuration must not be null");
    }

    public record Flight(
            double deceleration,
            double drag,
            double slowSpeed,
            double footHeight,
            double headHeight,
            double apexPerSquareMetre,
            double highestApex,
            double lowestCrossApex,
            double passArrivalSpeed,
            double crossArrivalSpeed,
            double maximumSpeed,
            double arrivalSlack,
            double passError,
            double crossError,
            double errorSkillGain,
            double clearanceDistance,
            double clearanceSpread,
            double clearanceSpeed,
            double clearanceApex,
            double deflectionReach,
            double deflectionChance,
            double deflectionRebound,
            double deflectionScatter) {
    }

    public record Control(
            double reach,
            double easySpeed,
            double cleanSpeed,
            double teammateChance,
            double teammateSkillGain,
            double teammateSpeedPenalty,
            double interceptionCeiling,
            double interceptionSteepness,
            double interceptionBalance,
            double interceptionSpeedScale,
            double interceptionSkillGain,
            double highBallFactor,
            double chaseOvershoot,
            double chasePlanningShare,
            double forecastSeconds,
            int forecasts,
            double keeperClaimDepth,
            double keeperClaimWidth) {
    }

    public record Aerial(
            double radius,
            double distanceWeight,
            double defenderEdge,
            double steepness,
            double floor,
            double ceiling,
            double keeperReach,
            double keeperCatchChance,
            double keeperSkillGain,
            double headerDepth) {
    }

    public record Recording(
            double circulationSeconds,
            int frameSteps,
            double areaDepth,
            double areaHalfWidth) {
    }

    public static BallConfig defaults() {
        Flight flight = new Flight(1.6, 0.09, 3, 1.0, 2.4, 0.005, 10, 3, 6, 9, 26, 1, 0.075, 0.07, 0.6, 28, 10, 18, 6,
                18, 0.35, 0.3, 8);
        Control control = new Control(1.5, 4, 14, 0.95, 0.07, 0.02, 0.6, 1.2, 0.75, 45, 0.15, 0.75, 0.6, 0.85, 0.25,
                14, 18, 22);
        Aerial aerial = new Aerial(3.5, 0.12, 0.1, 1.5, 0.1, 0.9, 4, 0.55, 0.6, 18);
        Recording recording = new Recording(10, 2, 16.5, 20.16);
        return new BallConfig(flight, control, aerial, recording);
    }
}
