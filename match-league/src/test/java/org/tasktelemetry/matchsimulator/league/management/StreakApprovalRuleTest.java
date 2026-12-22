package org.tasktelemetry.matchsimulator.league.management;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class StreakApprovalRuleTest {

    private final StreakApprovalRule rule = new StreakApprovalRule(ManagementProfile.defaults().streak());

    @Test
    void fourWinsInARowGiveTheBonusAndTheCounterRestartsFromZero() {
        ManagementApproval afterThree = approvalAfter(MatchOutcome.WON, MatchOutcome.WON, MatchOutcome.WON);

        StreakStep fourth = rule.advance(afterThree, MatchOutcome.WON);

        assertThat(afterThree.winningStreak()).isEqualTo(3);
        assertThat(fourth.winningStreak()).isZero();
        assertThat(fourth.losingStreak()).isZero();
        assertThat(fourth.changes()).containsExactly(new ApprovalChange(ApprovalReason.WIN_STREAK, 30, List.of("4")));
    }

    @Test
    void theWinsBeforeTheLastOneGiveNoChange() {
        ManagementApproval afterTwo = approvalAfter(MatchOutcome.WON, MatchOutcome.WON);

        StreakStep third = rule.advance(afterTwo, MatchOutcome.WON);

        assertThat(third.winningStreak()).isEqualTo(3);
        assertThat(third.changes()).isEmpty();
    }

    @Test
    void fourDefeatsInARowGiveThePenaltyAndTheCounterRestartsFromZero() {
        ManagementApproval afterThree = approvalAfter(MatchOutcome.LOST, MatchOutcome.LOST, MatchOutcome.LOST);

        StreakStep fourth = rule.advance(afterThree, MatchOutcome.LOST);

        assertThat(afterThree.losingStreak()).isEqualTo(3);
        assertThat(fourth.winningStreak()).isZero();
        assertThat(fourth.losingStreak()).isZero();
        assertThat(fourth.changes()).containsExactly(new ApprovalChange(ApprovalReason.LOSS_STREAK, -30,
                List.of("4")));
    }

    @Test
    void aDrawResetsBothCounters() {
        ManagementApproval afterWins = approvalAfter(MatchOutcome.WON, MatchOutcome.WON, MatchOutcome.WON);
        ManagementApproval afterLosses = approvalAfter(MatchOutcome.LOST, MatchOutcome.LOST);

        StreakStep afterDrawnWins = rule.advance(afterWins, MatchOutcome.DRAWN);
        StreakStep afterDrawnLosses = rule.advance(afterLosses, MatchOutcome.DRAWN);

        assertThat(afterDrawnWins.winningStreak()).isZero();
        assertThat(afterDrawnWins.losingStreak()).isZero();
        assertThat(afterDrawnWins.changes()).isEmpty();
        assertThat(afterDrawnLosses.winningStreak()).isZero();
        assertThat(afterDrawnLosses.losingStreak()).isZero();
    }

    @Test
    void aDefeatResetsTheWinsAndStartsALosingStreak() {
        ManagementApproval afterWins = approvalAfter(MatchOutcome.WON, MatchOutcome.WON, MatchOutcome.WON);

        StreakStep step = rule.advance(afterWins, MatchOutcome.LOST);

        assertThat(step.winningStreak()).isZero();
        assertThat(step.losingStreak()).isEqualTo(1);
        assertThat(step.changes()).isEmpty();
    }

    @Test
    void aWinResetsTheLossesAndStartsAWinningStreak() {
        ManagementApproval afterLosses = approvalAfter(MatchOutcome.LOST, MatchOutcome.LOST, MatchOutcome.LOST);

        StreakStep step = rule.advance(afterLosses, MatchOutcome.WON);

        assertThat(step.winningStreak()).isEqualTo(1);
        assertThat(step.losingStreak()).isZero();
        assertThat(step.changes()).isEmpty();
    }

    @Test
    void eightWinsInARowGiveTwoBonuses() {
        ManagementApproval current = ManagementApproval.opening();
        List<ApprovalChange> changes = new ArrayList<>();
        for (int match = 0; match < 8; match++) {
            StreakStep step = rule.advance(current, MatchOutcome.WON);
            current = current.withStreaks(step.winningStreak(), step.losingStreak());
            changes.addAll(step.changes());
        }

        assertThat(changes).hasSize(2);
        assertThat(changes).allSatisfy(change -> assertThat(change.reason()).isEqualTo(ApprovalReason.WIN_STREAK));
        assertThat(current.winningStreak()).isZero();
    }

    @Test
    void theLengthAndThePeaksComeFromTheProfile() {
        StreakProfile shortStreak = new StreakProfile(2, 11, -12);
        StreakApprovalRule shortRule = new StreakApprovalRule(shortStreak);
        ManagementApproval afterOne = ManagementApproval.opening().withStreaks(1, 0);
        ManagementApproval afterOneLoss = ManagementApproval.opening().withStreaks(0, 1);

        StreakStep won = shortRule.advance(afterOne, MatchOutcome.WON);
        StreakStep lost = shortRule.advance(afterOneLoss, MatchOutcome.LOST);

        assertThat(won.changes()).containsExactly(new ApprovalChange(ApprovalReason.WIN_STREAK, 11, List.of("2")));
        assertThat(lost.changes()).containsExactly(new ApprovalChange(ApprovalReason.LOSS_STREAK, -12,
                List.of("2")));
    }

    @ParameterizedTest
    @EnumSource(MatchOutcome.class)
    void theTwoStreaksGiveTheSameStepAsTheApprovalHoldingThem(MatchOutcome outcome) {
        ManagementApproval afterWins = approvalAfter(MatchOutcome.WON, MatchOutcome.WON, MatchOutcome.WON);
        ManagementApproval afterLosses = approvalAfter(MatchOutcome.LOST, MatchOutcome.LOST, MatchOutcome.LOST);

        StreakStep fromWins = rule.advance(afterWins.winningStreak(), afterWins.losingStreak(), outcome);
        StreakStep fromLosses = rule.advance(afterLosses.winningStreak(), afterLosses.losingStreak(), outcome);

        assertThat(fromWins).isEqualTo(rule.advance(afterWins, outcome));
        assertThat(fromLosses).isEqualTo(rule.advance(afterLosses, outcome));
    }

    private ManagementApproval approvalAfter(MatchOutcome... outcomes) {
        ManagementApproval current = ManagementApproval.opening();
        for (MatchOutcome outcome : outcomes) {
            StreakStep step = rule.advance(current, outcome);
            current = current.withStreaks(step.winningStreak(), step.losingStreak());
        }
        return current;
    }
}
