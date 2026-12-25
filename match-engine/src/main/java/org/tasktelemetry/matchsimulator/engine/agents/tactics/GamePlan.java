package org.tasktelemetry.matchsimulator.engine.agents.tactics;

import java.util.Objects;

public record GamePlan(Height height, Pressing pressing, Width width, Commitment commitment,
        Verticality verticality, Discipline discipline, Exertion exertion) {

    public enum ForwardRunners {
        NOBODY,
        FORWARDS,
        FORWARDS_AND_WIDE_MIDFIELDERS,
        FORWARDS_AND_MIDFIELDERS
    }

    public enum Outlets {
        NONE,
        FAR_SIDE_FORWARDS,
        ALL_FORWARDS
    }

    public record Height(double attackingShift, double defendingShift) {
    }

    public record Pressing(double counterPressShiftSeconds, double engageDepthShift) {
    }

    public record Width(double attackingShift, double defendingShift) {
    }

    public record Commitment(ForwardRunners forwardRunners, Outlets outlets) {

        public Commitment {
            Objects.requireNonNull(forwardRunners, "forward runners must not be null");
            Objects.requireNonNull(outlets, "outlets must not be null");
        }
    }

    public record Verticality(double forwardWeightShift, double breakShiftSeconds) {
    }

    public record Discipline(double foulRisk) {
    }

    public record Exertion(double offBallSpeedShare, double injuryRisk) {

        public Exertion {
            if (offBallSpeedShare <= 0 || offBallSpeedShare > 1) {
                throw new IllegalArgumentException("off-ball speed share must be in (0, 1], was "
                        + offBallSpeedShare);
            }
            if (injuryRisk < 0) {
                throw new IllegalArgumentException("injury risk must not be negative, was " + injuryRisk);
            }
        }
    }

    public GamePlan {
        Objects.requireNonNull(height, "plan height must not be null");
        Objects.requireNonNull(pressing, "plan pressing must not be null");
        Objects.requireNonNull(width, "plan width must not be null");
        Objects.requireNonNull(commitment, "plan commitment must not be null");
        Objects.requireNonNull(verticality, "plan verticality must not be null");
        Objects.requireNonNull(discipline, "plan discipline must not be null");
        Objects.requireNonNull(exertion, "plan exertion must not be null");
    }
}
