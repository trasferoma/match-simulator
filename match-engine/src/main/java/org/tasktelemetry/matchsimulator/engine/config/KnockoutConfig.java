package org.tasktelemetry.matchsimulator.engine.config;

import org.tasktelemetry.matchsimulator.engine.team.PlayerAttributes;

public record KnockoutConfig(
        int extraTimeStoppageMinutes,
        int kicksPerSide,
        double baseScoringProbability,
        double shooterWeight,
        double goalkeeperWeight,
        int neutralAttribute,
        double minimumScoringProbability,
        double maximumScoringProbability,
        double offTargetShare) {

    public KnockoutConfig {
        requireAtLeastOne("extra time stoppage minutes", extraTimeStoppageMinutes);
        requireAtLeastOne("kicks per side", kicksPerSide);
        requireProbability("base scoring probability", baseScoringProbability);
        requireNotNegativeAndFinite("shooter weight", shooterWeight);
        requireNotNegativeAndFinite("goalkeeper weight", goalkeeperWeight);
        requireNeutralAttributeInScale(neutralAttribute);
        requireProbability("minimum scoring probability", minimumScoringProbability);
        requireProbability("maximum scoring probability", maximumScoringProbability);
        requireProbability("off-target share", offTargetShare);
        requireMinimumNotAboveMaximum(minimumScoringProbability, maximumScoringProbability);
        requireBaseWithinLimits(baseScoringProbability, minimumScoringProbability, maximumScoringProbability);
    }

    public static KnockoutConfig defaults() {
        int extraTimeStoppageMinutes = 1;
        int kicksPerSide = 5;
        double baseScoringProbability = 0.75;
        double shooterWeight = 0.002;
        double goalkeeperWeight = 0.001;
        int neutralAttribute = 50;
        double minimumScoringProbability = 0.45;
        double maximumScoringProbability = 0.95;
        double offTargetShare = 0.30;
        return new KnockoutConfig(extraTimeStoppageMinutes, kicksPerSide, baseScoringProbability, shooterWeight,
                goalkeeperWeight, neutralAttribute, minimumScoringProbability, maximumScoringProbability,
                offTargetShare);
    }

    public double scoringProbabilityOf(int shooting, int goalkeeping) {
        double shooterEdge = shooterWeight * (shooting - neutralAttribute);
        double goalkeeperEdge = goalkeeperWeight * (goalkeeping - neutralAttribute);
        double probability = baseScoringProbability + shooterEdge - goalkeeperEdge;
        double atLeastTheMinimum = Math.max(minimumScoringProbability, probability);
        return Math.min(maximumScoringProbability, atLeastTheMinimum);
    }

    private static void requireAtLeastOne(String name, int value) {
        if (value < 1) {
            throw new IllegalArgumentException(name + " must be at least 1, was " + value);
        }
    }

    private static void requireProbability(String name, double value) {
        boolean isProbability = value >= 0.0 && value <= 1.0;
        if (!isProbability) {
            throw new IllegalArgumentException(name + " must be between 0.0 and 1.0, was " + value);
        }
    }

    private static void requireNotNegativeAndFinite(String name, double value) {
        boolean isNotNegativeAndFinite = value >= 0.0 && !Double.isInfinite(value);
        if (!isNotNegativeAndFinite) {
            throw new IllegalArgumentException(name + " must not be negative and must be finite, was " + value);
        }
    }

    private static void requireNeutralAttributeInScale(int neutralAttribute) {
        boolean isAboveMinimum = neutralAttribute >= PlayerAttributes.MIN_VALUE;
        boolean isInScale = isAboveMinimum && neutralAttribute <= PlayerAttributes.MAX_VALUE;
        if (!isInScale) {
            throw new IllegalArgumentException("neutral attribute must be between " + PlayerAttributes.MIN_VALUE
                    + " and " + PlayerAttributes.MAX_VALUE + ", was " + neutralAttribute);
        }
    }

    private static void requireMinimumNotAboveMaximum(double minimum, double maximum) {
        if (minimum > maximum) {
            throw new IllegalArgumentException("minimum scoring probability must not exceed the maximum, were "
                    + minimum + " and " + maximum);
        }
    }

    private static void requireBaseWithinLimits(double base, double minimum, double maximum) {
        boolean isWithinLimits = base >= minimum && base <= maximum;
        if (!isWithinLimits) {
            throw new IllegalArgumentException("base scoring probability must be between the minimum " + minimum
                    + " and the maximum " + maximum + ", was " + base);
        }
    }
}
