package org.tasktelemetry.matchsimulator.league.management;

public record StreakProfile(int length, int winBonusTenths, int lossPenaltyTenths) {

    private static final int MINIMUM_LENGTH = 2;

    public StreakProfile {
        requireMinimumLength(length);
        requirePositiveWinBonus(winBonusTenths);
        requireNegativeLossPenalty(lossPenaltyTenths);
    }

    private static void requireMinimumLength(int length) {
        if (length < MINIMUM_LENGTH) {
            throw new IllegalArgumentException("streak length must be at least " + MINIMUM_LENGTH + ", found "
                    + length);
        }
    }

    private static void requirePositiveWinBonus(int winBonusTenths) {
        if (winBonusTenths <= 0) {
            throw new IllegalArgumentException("streak win bonus must be positive, found " + winBonusTenths);
        }
    }

    private static void requireNegativeLossPenalty(int lossPenaltyTenths) {
        if (lossPenaltyTenths >= 0) {
            throw new IllegalArgumentException("streak loss penalty must be negative, found " + lossPenaltyTenths);
        }
    }
}
