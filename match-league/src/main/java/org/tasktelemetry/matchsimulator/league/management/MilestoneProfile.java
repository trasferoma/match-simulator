package org.tasktelemetry.matchsimulator.league.management;

import java.util.Objects;

public record MilestoneProfile(int cupFinalReachedTenths, int cupWonTenths, int promotionTenths,
        int relegationTenths, int cupTargetAboveTenths, int cupTargetOnTenths, int cupTargetBelowTenths,
        double cupTargetMinReachProbability, SurpriseProfile surprise) {

    public MilestoneProfile {
        requireNonNegative("cup final reached bonus", cupFinalReachedTenths);
        requireNonNegative("cup won bonus", cupWonTenths);
        requirePositivePromotion(promotionTenths);
        requireNegativeRelegation(relegationTenths);
        requirePositiveCupTargetAbove(cupTargetAboveTenths);
        requireNonNegative("cup target on bonus", cupTargetOnTenths);
        requireNegativeCupTargetBelow(cupTargetBelowTenths);
        requireProbabilityBetweenZeroAndOneExcluded(cupTargetMinReachProbability);
        Objects.requireNonNull(surprise, "surprise profile must not be null");
    }

    private static void requireNonNegative(String name, int value) {
        if (value < 0) {
            throw new IllegalArgumentException(name + " must not be negative, found " + value);
        }
    }

    private static void requirePositivePromotion(int promotionTenths) {
        if (promotionTenths <= 0) {
            throw new IllegalArgumentException("promotion bonus must be positive, found " + promotionTenths);
        }
    }

    private static void requireNegativeRelegation(int relegationTenths) {
        if (relegationTenths >= 0) {
            throw new IllegalArgumentException("relegation penalty must be negative, found " + relegationTenths);
        }
    }

    private static void requirePositiveCupTargetAbove(int cupTargetAboveTenths) {
        if (cupTargetAboveTenths <= 0) {
            throw new IllegalArgumentException("cup target above bonus must be positive, found "
                    + cupTargetAboveTenths);
        }
    }

    private static void requireNegativeCupTargetBelow(int cupTargetBelowTenths) {
        if (cupTargetBelowTenths >= 0) {
            throw new IllegalArgumentException("cup target below penalty must be negative, found "
                    + cupTargetBelowTenths);
        }
    }

    private static void requireProbabilityBetweenZeroAndOneExcluded(double probability) {
        if (!Double.isFinite(probability) || probability <= 0 || probability >= 1) {
            throw new IllegalArgumentException("cup target minimum reach probability must be finite and between 0 "
                    + "and 1, both excluded, found " + probability);
        }
    }
}
