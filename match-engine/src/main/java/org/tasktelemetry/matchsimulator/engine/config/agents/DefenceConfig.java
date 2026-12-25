package org.tasktelemetry.matchsimulator.engine.config.agents;

import java.util.Objects;

public record DefenceConfig(Pressing pressing, Marking marking, Transition transition) {

    public DefenceConfig {
        Objects.requireNonNull(pressing, "pressing configuration must not be null");
        Objects.requireNonNull(marking, "marking configuration must not be null");
        Objects.requireNonNull(transition, "transition configuration must not be null");
    }

    public record Pressing(
            double anticipationSeconds,
            double pressSpeed,
            double contactGap,
            double containGap,
            double containSpeed,
            double containTolerance,
            double engageDepth,
            double reactionSeconds,
            double coverDepth,
            double coverRange,
            double coverSpacing,
            double incumbentBonus) {
    }

    public record Marking(
            int markedThreats,
            double radius,
            double boxRadius,
            double boxThreatDepth,
            double dangerousDepth,
            double widePenalty,
            double beatenPenalty,
            double goalSideGap,
            double anticipationSeconds,
            double urgentSpeed,
            double easySpeed,
            double tightness,
            double incumbentBonus) {
    }

    public record Transition(double breakSeconds, double counterPressSeconds) {
    }

    public static DefenceConfig defaults() {
        Pressing pressing = new Pressing(0.5, 8, 1, 6, 5, 1.75, 60, 1, 62, 14, 3.5, 2);
        Marking marking = new Marking(3, 14, 24, 20, 35, 0.5, 4, 1.5, 0.45, 7, 4, 0.75, 3);
        Transition transition = new Transition(3, 3);
        return new DefenceConfig(pressing, marking, transition);
    }
}
