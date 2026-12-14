package org.tasktelemetry.matchsimulator.league.management;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public record ManagementApproval(
        int valueTenths,
        int winningStreak,
        int losingStreak,
        int lastClosingAppliedTenths,
        List<ApprovalChange> lastClosingChanges,
        List<ApprovalChange> recentChanges) {

    public ManagementApproval {
        Objects.requireNonNull(lastClosingChanges, "last closing changes must not be null");
        Objects.requireNonNull(recentChanges, "recent changes must not be null");
        lastClosingChanges = List.copyOf(lastClosingChanges);
        recentChanges = List.copyOf(recentChanges);
        requireNonNegative("approval value", valueTenths);
        requireNonNegative("winning streak", winningStreak);
        requireNonNegative("losing streak", losingStreak);
        requireNotBothStreaksRunning(winningStreak, losingStreak);
        requireNoAppliedTotalWithoutChanges(lastClosingAppliedTenths, lastClosingChanges);
    }

    public static ManagementApproval opening() {
        ManagementProfile profile = ManagementProfile.defaults();
        return opening(profile);
    }

    public static ManagementApproval opening(ManagementProfile profile) {
        int openingTenths = profile.scale().openingTenths();
        List<ApprovalChange> noChanges = List.of();
        return new ManagementApproval(openingTenths, 0, 0, 0, noChanges, noChanges);
    }

    public ManagementApproval applying(List<ApprovalChange> changes, ManagementProfile profile) {
        int requestedTenths = totalOf(changes);
        int limitedTenths = limitDrop(requestedTenths, profile);
        int newValueTenths = clampToScale(valueTenths + limitedTenths, profile);
        int appliedTenths = newValueTenths - valueTenths;
        List<ApprovalChange> newRecentChanges = recentChangesAfterThisClosing(profile);
        return new ManagementApproval(newValueTenths, winningStreak, losingStreak, appliedTenths, changes,
                newRecentChanges);
    }

    public ManagementApproval applyingSeasonEnd(ApprovalChange change, ManagementProfile profile) {
        return applyingBeyondDropLimit(change, profile);
    }

    public ManagementApproval applyingBeyondDropLimit(ApprovalChange change, ManagementProfile profile) {
        int requestedValueTenths = valueTenths + change.deltaTenths();
        int newValueTenths = clampToScale(requestedValueTenths, profile);
        int appliedByTheChange = newValueTenths - valueTenths;
        int appliedTenths = lastClosingAppliedTenths + appliedByTheChange;
        List<ApprovalChange> closingChanges = lastClosingChangesWith(change);
        return new ManagementApproval(newValueTenths, winningStreak, losingStreak, appliedTenths, closingChanges,
                recentChanges);
    }

    public ManagementApproval withStreaks(int winning, int losing) {
        return new ManagementApproval(valueTenths, winning, losing, lastClosingAppliedTenths, lastClosingChanges,
                recentChanges);
    }

    public ManagementApproval carriedToNextSeason(ManagementProfile profile) {
        ManagementApproval withoutStreaks = withStreaks(0, 0);
        int floorTenths = profile.scale().confirmationFloorTenths();
        if (valueTenths >= floorTenths) {
            return withoutStreaks;
        }
        ApprovalChange confirmation = confirmationUpTo(floorTenths);
        List<ApprovalChange> confirmations = List.of(confirmation);
        return withoutStreaks.applying(confirmations, profile);
    }

    private ApprovalChange confirmationUpTo(int floorTenths) {
        int raiseTenths = floorTenths - valueTenths;
        String floorPoints = String.valueOf(floorTenths / 10);
        List<String> arguments = List.of(floorPoints);
        return new ApprovalChange(ApprovalReason.SEASON_CONFIRMATION, raiseTenths, arguments);
    }

    private static int totalOf(List<ApprovalChange> changes) {
        return changes.stream()
                .mapToInt(ApprovalChange::deltaTenths)
                .sum();
    }

    private static int limitDrop(int requestedTenths, ManagementProfile profile) {
        int maxDropTenths = profile.scale().maxDropPerClosingTenths();
        return Math.max(requestedTenths, -maxDropTenths);
    }

    private static int clampToScale(int tenths, ManagementProfile profile) {
        int minimumTenths = profile.scale().minimumTenths();
        int maximumTenths = profile.scale().maximumTenths();
        int cappedTenths = Math.min(maximumTenths, tenths);
        return Math.max(minimumTenths, cappedTenths);
    }

    private List<ApprovalChange> recentChangesAfterThisClosing(ManagementProfile profile) {
        List<ApprovalChange> withLastClosing = new ArrayList<>(recentChanges);
        withLastClosing.addAll(lastClosingChanges);
        int kept = profile.scale().recentChangesKept();
        int count = withLastClosing.size();
        int surplus = count - kept;
        int firstKept = Math.max(0, surplus);
        return withLastClosing.subList(firstKept, count);
    }

    private List<ApprovalChange> lastClosingChangesWith(ApprovalChange change) {
        List<ApprovalChange> closingChanges = new ArrayList<>(lastClosingChanges);
        closingChanges.add(change);
        return closingChanges;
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

    private static void requireNoAppliedTotalWithoutChanges(int appliedTenths, List<ApprovalChange> changes) {
        if (changes.isEmpty() && appliedTenths != 0) {
            throw new IllegalArgumentException("last closing applied total must be zero without changes, found "
                    + appliedTenths);
        }
    }
}
