package org.tasktelemetry.matchsimulator.league.management;

public record MilestoneProfile(int cupFinalReachedTenths, int cupWonTenths, int promotionTenths,
        int relegationTenths) {

    public MilestoneProfile {
        requireNonNegative("cup final reached bonus", cupFinalReachedTenths);
        requireNonNegative("cup won bonus", cupWonTenths);
        requirePositivePromotion(promotionTenths);
        requireNegativeRelegation(relegationTenths);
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
}
