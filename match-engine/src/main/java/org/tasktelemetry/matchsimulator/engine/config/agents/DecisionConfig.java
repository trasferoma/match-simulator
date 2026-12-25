package org.tasktelemetry.matchsimulator.engine.config.agents;

import java.util.Objects;

public record DecisionConfig(Timing timing, Value value, Passing passing, Crossing crossing, Support support) {

    public DecisionConfig {
        Objects.requireNonNull(timing, "decision timing must not be null");
        Objects.requireNonNull(value, "pitch value configuration must not be null");
        Objects.requireNonNull(passing, "passing configuration must not be null");
        Objects.requireNonNull(crossing, "crossing configuration must not be null");
        Objects.requireNonNull(support, "support run configuration must not be null");
    }

    public record Timing(
            int decisionSteps,
            int decisionSpreadSteps,
            int settleSteps,
            int settleSpreadSteps) {
    }

    public record Value(
            double keep,
            double buildUp,
            double nearGoal,
            double widePenalty,
            double noise,
            double noiseBase) {
    }

    public record Passing(
            double minimumDistance,
            double maximumDistance,
            double loftedDistance,
            double highMinimumDistance,
            double highSuccess,
            double leadSpeed,
            double throughLead,
            double throughFromDepth,
            double throughPenalty,
            double keeperPenalty,
            double opennessBase,
            double opennessSpace,
            double riskDistance,
            double risk,
            double riskSkillGain,
            double laneBase,
            double laneScale,
            double laneFloor,
            double laneCeiling,
            double laneReach,
            double laneReachGrowth,
            double laneStart,
            double widestMargin,
            double forwardWeight,
            double advanceScale,
            double breakForwardWeight) {
    }

    public record Crossing(
            double fromDepth,
            double fromWidth,
            double value,
            double markerWeight,
            double boxDepth,
            double boxHalfWidth,
            double cornerDepth) {
    }

    public record Support(
            int intervalSteps,
            int candidates,
            double radius,
            double crowdingRadius,
            double crowdingPenalty,
            double advanceWeight,
            double forwardRunChance,
            double forwardRunDepth,
            double runSpeedShare,
            double lineMisjudgement,
            double misjudgementBase,
            double depthMargin,
            double widthMargin,
            double opennessCap,
            double breakDepth,
            double wideShare) {
    }

    public static DecisionConfig defaults() {
        Timing timing = new Timing(3, 3, 25, 24);
        Value value = new Value(0.05, 0.04, 0.16, 0.6, 0.02, 1.5);
        Passing passing = new Passing(4, 45, 28, 14, 0.62, 15, 6, 35, 0.01, 0.015, 0.2, 5, 80, 0.7, 0.12, 0.55, 4,
                0.08, 0.97, 0.8, 0.09, 0.03, 10, 0.004, 30, 0.02);
        Crossing crossing = new Crossing(78, 13, 0.11, 0.3, 88.5, 20, 94);
        Support support = new Support(28, 6, 8, 8, 3, 0.15, 0.12, 14, 0.92, 3.6, 1.3, 3, 2, 10, 16, 0.25);
        return new DecisionConfig(timing, value, passing, crossing, support);
    }
}
