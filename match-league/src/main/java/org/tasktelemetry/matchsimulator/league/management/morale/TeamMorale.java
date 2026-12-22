package org.tasktelemetry.matchsimulator.league.management.morale;

import java.util.List;

import org.tasktelemetry.matchsimulator.league.management.ApprovalChange;

public record TeamMorale(int valueTenths, int winningStreak, int losingStreak) {

    public TeamMorale {
        requireNonNegative("morale value", valueTenths);
        requireNonNegative("winning streak", winningStreak);
        requireNonNegative("losing streak", losingStreak);
        requireNotBothStreaksRunning(winningStreak, losingStreak);
    }

    public static TeamMorale opening() {
        MoraleProfile profile = MoraleProfile.defaults();
        return opening(profile);
    }

    public static TeamMorale opening(MoraleProfile profile) {
        return new TeamMorale(profile.openingTenths(), 0, 0);
    }

    public TeamMorale applying(List<ApprovalChange> changes, MoraleProfile profile) {
        int totalTenths = totalOf(changes);
        return shiftedBy(totalTenths, profile);
    }

    public TeamMorale shiftedBy(int deltaTenths, MoraleProfile profile) {
        int newValueTenths = clampToScale(valueTenths + deltaTenths, profile);
        return new TeamMorale(newValueTenths, winningStreak, losingStreak);
    }

    public TeamMorale withStreaks(int winning, int losing) {
        return new TeamMorale(valueTenths, winning, losing);
    }

    private static int totalOf(List<ApprovalChange> changes) {
        return changes.stream()
                .mapToInt(ApprovalChange::deltaTenths)
                .sum();
    }

    private static int clampToScale(int tenths, MoraleProfile profile) {
        int cappedTenths = Math.min(profile.maximumTenths(), tenths);
        return Math.max(profile.minimumTenths(), cappedTenths);
    }

    private static void requireNonNegative(String name, int value) {
        if (value < 0) {
            throw new IllegalArgumentException(name + " must not be negative, found " + value);
        }
    }

    private static void requireNotBothStreaksRunning(int winningStreak, int losingStreak) {
        if (winningStreak > 0 && losingStreak > 0) {
            throw new IllegalArgumentException("winning and losing streaks must not both be running, found "
                    + winningStreak + " and " + losingStreak);
        }
    }
}
