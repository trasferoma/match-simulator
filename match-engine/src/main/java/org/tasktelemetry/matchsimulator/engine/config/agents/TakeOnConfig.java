package org.tasktelemetry.matchsimulator.engine.config.agents;

import java.util.Objects;

public record TakeOnConfig(Trigger trigger, Timing timing, Run run, Odds odds, Appetite appetite) {

    public TakeOnConfig {
        Objects.requireNonNull(trigger, "take-on trigger must not be null");
        Objects.requireNonNull(timing, "take-on timing must not be null");
        Objects.requireNonNull(run, "take-on run must not be null");
        Objects.requireNonNull(odds, "take-on odds must not be null");
        Objects.requireNonNull(appetite, "take-on appetite must not be null");
    }

    public record Trigger(
            double engageDistance,
            double pressedDistance,
            int pressedSteps,
            int protectionSteps,
            int quietSteps) {
    }

    public record Timing(
            int attemptSteps,
            int releaseSteps,
            int releaseSpreadSteps,
            int shieldSteps,
            int shieldSpreadSteps,
            int breakAwaySteps,
            int beatenSteps,
            int beatenSpreadSteps) {
    }

    public record Run(
            double contactDistance,
            double passingDepth,
            double passingOffset,
            double exitDepth,
            double exitOffset,
            double sideDeadZone,
            double takeOnSpeedShare,
            double challengeSpeed,
            double edgeMargin) {
    }

    public record Odds(
            double dribblingWeight,
            double tacklingWeight,
            double positioningWeight,
            double attackerEdge,
            double steepness,
            double floor,
            double ceiling,
            double shieldFloor,
            double shieldCeiling) {
    }

    public record Appetite(
            double takeOn,
            double release,
            double shield,
            double ownThirdDepth,
            double finalThirdDepth,
            double ownThirdFactor,
            double finalThirdFactor,
            double wideDistance,
            double wideFactor,
            double spaceProbeDepth,
            double openSpace,
            double leastSpaceFactor) {
    }

    public static TakeOnConfig defaults() {
        Trigger trigger = new Trigger(2.8, 3, 6, 8, 15);
        Timing timing = new Timing(20, 3, 3, 6, 4, 10, 8, 5);
        Run run = new Run(1.8, 2, 2, 8, 2.5, 0.3, 0.85, 6, 1);
        Odds odds = new Odds(0.65, 0.4, 0.3, 0.02, 1.5, 0.15, 0.8, 0.05, 0.45);
        Appetite appetite = new Appetite(3, 0.6, 0.5, 35, 70, 0.2, 1.6, 18, 1.4, 4, 8, 0.25);
        return new TakeOnConfig(trigger, timing, run, odds, appetite);
    }
}
