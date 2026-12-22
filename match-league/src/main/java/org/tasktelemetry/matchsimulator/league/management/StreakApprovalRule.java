package org.tasktelemetry.matchsimulator.league.management;

import java.util.List;
import java.util.Objects;

public final class StreakApprovalRule {

    private static final List<ApprovalChange> NO_CHANGES = List.of();

    private final StreakProfile profile;

    public StreakApprovalRule(StreakProfile profile) {
        this.profile = Objects.requireNonNull(profile, "streak profile must not be null");
    }

    public StreakStep advance(ManagementApproval current, MatchOutcome outcome) {
        Objects.requireNonNull(current, "current approval must not be null");
        return advance(current.winningStreak(), current.losingStreak(), outcome);
    }

    public StreakStep advance(int winningStreak, int losingStreak, MatchOutcome outcome) {
        Objects.requireNonNull(outcome, "match outcome must not be null");
        return switch (outcome) {
            case WON -> afterWin(winningStreak);
            case LOST -> afterLoss(losingStreak);
            case DRAWN -> new StreakStep(0, 0, NO_CHANGES);
        };
    }

    private StreakStep afterWin(int winningStreak) {
        int streak = winningStreak + 1;
        if (streak < profile.length()) {
            return new StreakStep(streak, 0, NO_CHANGES);
        }
        ApprovalChange bonus = streakChange(ApprovalReason.WIN_STREAK, profile.winBonusTenths());
        List<ApprovalChange> changes = List.of(bonus);
        return new StreakStep(0, 0, changes);
    }

    private StreakStep afterLoss(int losingStreak) {
        int streak = losingStreak + 1;
        if (streak < profile.length()) {
            return new StreakStep(0, streak, NO_CHANGES);
        }
        ApprovalChange penalty = streakChange(ApprovalReason.LOSS_STREAK, profile.lossPenaltyTenths());
        List<ApprovalChange> changes = List.of(penalty);
        return new StreakStep(0, 0, changes);
    }

    private ApprovalChange streakChange(ApprovalReason reason, int deltaTenths) {
        String length = String.valueOf(profile.length());
        List<String> arguments = List.of(length);
        return new ApprovalChange(reason, deltaTenths, arguments);
    }
}
