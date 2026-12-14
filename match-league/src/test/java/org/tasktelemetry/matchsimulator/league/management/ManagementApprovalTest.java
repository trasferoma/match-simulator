package org.tasktelemetry.matchsimulator.league.management;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;

class ManagementApprovalTest {

    private final ManagementProfile profile = ManagementProfile.defaults();

    @Test
    void theOpeningApprovalIsFiftyPointsWithNoStreaksAndNoHistory() {
        ManagementApproval opening = ManagementApproval.opening();

        assertThat(opening.valueTenths()).isEqualTo(500);
        assertThat(opening.winningStreak()).isZero();
        assertThat(opening.losingStreak()).isZero();
        assertThat(opening.lastClosingAppliedTenths()).isZero();
        assertThat(opening.lastClosingChanges()).isEmpty();
        assertThat(opening.recentChanges()).isEmpty();
    }

    @Test
    void theOpeningApprovalFollowsTheProfile() {
        ApprovalScaleProfile scale = new ApprovalScaleProfile(300, 0, 1000, 100, List.of(200, 400, 600, 800), 6, 350);
        ManagementProfile customProfile = new ManagementProfile(scale, profile.matchImpact(),
                profile.standingsImpact(), profile.streak(), profile.milestones());

        ManagementApproval opening = ManagementApproval.opening(customProfile);

        assertThat(opening.valueTenths()).isEqualTo(300);
    }

    @Test
    void applyingAddsUpTheChangesAndKeepsThemAsTheLastClosing() {
        List<ApprovalChange> changes = List.of(change(ApprovalReason.MATCH_WON, 27),
                change(ApprovalReason.STANDINGS_ON_TARGET, 3));

        ManagementApproval applied = ManagementApproval.opening().applying(changes, profile);

        assertThat(applied.valueTenths()).isEqualTo(530);
        assertThat(applied.lastClosingAppliedTenths()).isEqualTo(30);
        assertThat(applied.lastClosingChanges()).isEqualTo(changes);
    }

    @Test
    void applyingStopsAtTheMaximum() {
        ManagementApproval nearTheTop = approval(990, 0, 0, 0, List.of(), List.of());

        ManagementApproval applied = nearTheTop.applying(List.of(change(ApprovalReason.MATCH_WON, 50)), profile);

        assertThat(applied.valueTenths()).isEqualTo(1000);
        assertThat(applied.lastClosingAppliedTenths()).isEqualTo(10);
    }

    @Test
    void applyingStopsAtTheMinimum() {
        ManagementApproval nearTheBottom = approval(30, 0, 0, 0, List.of(), List.of());

        ManagementApproval applied = nearTheBottom.applying(List.of(change(ApprovalReason.MATCH_LOST, -50)), profile);

        assertThat(applied.valueTenths()).isZero();
        assertThat(applied.lastClosingAppliedTenths()).isEqualTo(-30);
    }

    @Test
    void aDropBeyondTheLimitFallsOnlyByTheLimitButTheChangesKeepTheirOwnValues() {
        ApprovalChange heavyLoss = change(ApprovalReason.MATCH_LOST, -250);

        ManagementApproval applied = ManagementApproval.opening().applying(List.of(heavyLoss), profile);

        assertThat(applied.valueTenths()).isEqualTo(400);
        assertThat(applied.lastClosingAppliedTenths()).isEqualTo(-100);
        assertThat(applied.lastClosingChanges()).containsExactly(heavyLoss);
    }

    @Test
    void theLastClosingOfBeforeMovesAmongTheRecentChanges() {
        ApprovalChange first = change(ApprovalReason.MATCH_WON, 27);
        ApprovalChange second = change(ApprovalReason.MATCH_LOST, -20);
        ManagementApproval afterFirst = ManagementApproval.opening().applying(List.of(first), profile);

        ManagementApproval afterSecond = afterFirst.applying(List.of(second), profile);

        assertThat(afterSecond.lastClosingChanges()).containsExactly(second);
        assertThat(afterSecond.recentChanges()).containsExactly(first);
    }

    @Test
    void theRecentChangesAreCutToTheConfiguredNumberAndTheOldestLeave() {
        ManagementApproval approval = ManagementApproval.opening();
        for (int delta = 1; delta <= 8; delta++) {
            approval = approval.applying(List.of(change(ApprovalReason.MATCH_WON, delta)), profile);
        }

        assertThat(approval.lastClosingChanges()).extracting(ApprovalChange::deltaTenths).containsExactly(8);
        assertThat(approval.recentChanges()).extracting(ApprovalChange::deltaTenths)
                .containsExactly(2, 3, 4, 5, 6, 7);
    }

    @Test
    void applyingNothingEmptiesTheLastClosingAndMovesTheOldOnesAmongTheRecentChanges() {
        ApprovalChange first = change(ApprovalReason.MATCH_WON, 27);
        ManagementApproval afterFirst = ManagementApproval.opening().applying(List.of(first), profile);

        ManagementApproval afterNothing = afterFirst.applying(List.of(), profile);

        assertThat(afterNothing.valueTenths()).isEqualTo(afterFirst.valueTenths());
        assertThat(afterNothing.lastClosingChanges()).isEmpty();
        assertThat(afterNothing.lastClosingAppliedTenths()).isZero();
        assertThat(afterNothing.recentChanges()).containsExactly(first);
    }

    @Test
    void applyingNothingTwiceKeepsTheRecentChangesAsTheyAre() {
        ApprovalChange first = change(ApprovalReason.MATCH_WON, 27);
        ManagementApproval afterFirst = ManagementApproval.opening().applying(List.of(first), profile);

        ManagementApproval afterTwoEmptyClosings = afterFirst.applying(List.of(), profile).applying(List.of(), profile);

        assertThat(afterTwoEmptyClosings.recentChanges()).containsExactly(first);
    }

    @Test
    void applyingDoesNotTouchTheStreaks() {
        ManagementApproval running = approval(500, 2, 0, 0, List.of(), List.of());

        ManagementApproval applied = running.applying(List.of(change(ApprovalReason.MATCH_WON, 27)), profile);

        assertThat(applied.winningStreak()).isEqualTo(2);
        assertThat(applied.losingStreak()).isZero();
    }

    @Test
    void theSeasonEndIsNotLimitedAndJoinsTheLastClosing() {
        ApprovalChange heavyLoss = change(ApprovalReason.MATCH_LOST, -300);
        ApprovalChange relegation = change(ApprovalReason.RELEGATION, -150);
        ManagementApproval afterLastRound = ManagementApproval.opening().applying(List.of(heavyLoss), profile);

        ManagementApproval afterSeasonEnd = afterLastRound.applyingSeasonEnd(relegation, profile);

        assertThat(afterSeasonEnd.valueTenths()).isEqualTo(250);
        assertThat(afterSeasonEnd.lastClosingAppliedTenths()).isEqualTo(-250);
        assertThat(afterSeasonEnd.lastClosingChanges()).containsExactly(heavyLoss, relegation);
        assertThat(afterSeasonEnd.recentChanges()).isEqualTo(afterLastRound.recentChanges());
    }

    @Test
    void theSeasonEndStopsAtTheMinimum() {
        ManagementApproval nearTheBottom = approval(100, 0, 0, 0, List.of(), List.of());

        ManagementApproval afterSeasonEnd = nearTheBottom
                .applyingSeasonEnd(change(ApprovalReason.RELEGATION, -150), profile);

        assertThat(afterSeasonEnd.valueTenths()).isZero();
        assertThat(afterSeasonEnd.lastClosingAppliedTenths()).isEqualTo(-100);
    }

    @Test
    void aChangeBeyondTheDropLimitFallsBelowTheLimitOfTheClosingAndJoinsItsChanges() {
        ApprovalChange heavyLoss = change(ApprovalReason.MATCH_LOST, -250);
        ApprovalChange lowFinances = change(ApprovalReason.FINANCES_NEGATIVE, -80);
        ManagementApproval afterClosing = ManagementApproval.opening().applying(List.of(heavyLoss), profile);

        ManagementApproval afterFinances = afterClosing.applyingBeyondDropLimit(lowFinances, profile);

        assertThat(afterClosing.valueTenths()).isEqualTo(400);
        assertThat(afterFinances.valueTenths()).isEqualTo(320);
        assertThat(afterFinances.lastClosingAppliedTenths()).isEqualTo(-180);
        assertThat(afterFinances.lastClosingChanges()).containsExactly(heavyLoss, lowFinances);
        assertThat(afterFinances.recentChanges()).isEqualTo(afterClosing.recentChanges());
    }

    @Test
    void aChangeBeyondTheDropLimitAloneIsNotLimitedToTheDropOfAClosing() {
        ApprovalChange bigDrop = change(ApprovalReason.FINANCES_NEGATIVE, -300);

        ManagementApproval applied = ManagementApproval.opening().applyingBeyondDropLimit(bigDrop, profile);

        assertThat(applied.valueTenths()).isEqualTo(200);
        assertThat(applied.lastClosingAppliedTenths()).isEqualTo(-300);
    }

    @Test
    void aChangeBeyondTheDropLimitStaysBetweenZeroAndOneHundred() {
        ApprovalChange lowFinances = change(ApprovalReason.FINANCES_LOW, -30);
        ManagementApproval nearTheBottom = approval(20, 0, 0, 0, List.of(), List.of());

        ManagementApproval applied = nearTheBottom.applyingBeyondDropLimit(lowFinances, profile);

        assertThat(applied.valueTenths()).isZero();
        assertThat(applied.lastClosingAppliedTenths()).isEqualTo(-20);
        assertThat(applied.lastClosingChanges()).containsExactly(lowFinances);
    }

    @Test
    void theSeasonEndAndTheChangeBeyondTheDropLimitAreTheSameOperation() {
        ApprovalChange relegation = change(ApprovalReason.RELEGATION, -150);
        ManagementApproval start = approval(700, 1, 0, 0, List.of(), List.of());

        ManagementApproval atSeasonEnd = start.applyingSeasonEnd(relegation, profile);
        ManagementApproval beyondTheLimit = start.applyingBeyondDropLimit(relegation, profile);

        assertThat(beyondTheLimit).isEqualTo(atSeasonEnd);
    }

    @Test
    void withStreaksChangesOnlyTheCounters() {
        ApprovalChange recent = change(ApprovalReason.MATCH_WON, 27);
        ManagementApproval approval = approval(600, 0, 0, 27, List.of(recent), List.of(recent));

        ManagementApproval changed = approval.withStreaks(3, 0);

        assertThat(changed.winningStreak()).isEqualTo(3);
        assertThat(changed.losingStreak()).isZero();
        assertThat(changed.valueTenths()).isEqualTo(600);
        assertThat(changed.lastClosingAppliedTenths()).isEqualTo(27);
        assertThat(changed.lastClosingChanges()).containsExactly(recent);
        assertThat(changed.recentChanges()).containsExactly(recent);
    }

    @Test
    void withStreaksRejectsNegativeCounters() {
        ManagementApproval opening = ManagementApproval.opening();

        assertThatIllegalArgumentException()
                .isThrownBy(() -> opening.withStreaks(-1, 0))
                .withMessageContaining("winning streak");
    }

    @Test
    void carriedToNextSeasonResetsTheStreaksAndKeepsTheRest() {
        ApprovalChange closing = change(ApprovalReason.MATCH_LOST, -20);
        ApprovalChange older = change(ApprovalReason.MATCH_WON, 27);
        ManagementApproval approval = approval(600, 0, 3, -20, List.of(closing), List.of(older));

        ManagementApproval carried = approval.carriedToNextSeason(profile);

        assertThat(carried.winningStreak()).isZero();
        assertThat(carried.losingStreak()).isZero();
        assertThat(carried.valueTenths()).isEqualTo(600);
        assertThat(carried.lastClosingAppliedTenths()).isEqualTo(-20);
        assertThat(carried.lastClosingChanges()).containsExactly(closing);
        assertThat(carried.recentChanges()).containsExactly(older);
    }

    @Test
    void aValueBelowTheFloorIsRaisedToItWithAConfirmationThatBecomesTheLastClosing() {
        ManagementApproval atTheEnd = approval(0, 0, 0, 0, List.of(), List.of());

        ManagementApproval carried = atTheEnd.carriedToNextSeason(profile);

        assertThat(carried.valueTenths()).isEqualTo(350);
        assertThat(carried.lastClosingAppliedTenths()).isEqualTo(350);
        assertThat(carried.lastClosingChanges()).containsExactly(confirmation(350, "35"));
    }

    @Test
    void aValueOnePointBelowTheFloorIsRaisedByOneTenth() {
        ManagementApproval atTheEnd = approval(349, 0, 0, 0, List.of(), List.of());

        ManagementApproval carried = atTheEnd.carriedToNextSeason(profile);

        assertThat(carried.valueTenths()).isEqualTo(350);
        assertThat(carried.lastClosingChanges()).containsExactly(confirmation(1, "35"));
    }

    @Test
    void aValueOnTheFloorOrAboveIsCarriedWithoutAConfirmation() {
        ApprovalChange closing = change(ApprovalReason.MATCH_LOST, -20);
        ApprovalChange older = change(ApprovalReason.MATCH_WON, 27);
        ManagementApproval onTheFloor = approval(350, 0, 0, -20, List.of(closing), List.of(older));
        ManagementApproval aboveTheFloor = approval(351, 0, 0, -20, List.of(closing), List.of(older));

        ManagementApproval carriedFromTheFloor = onTheFloor.carriedToNextSeason(profile);
        ManagementApproval carriedFromAbove = aboveTheFloor.carriedToNextSeason(profile);

        assertThat(carriedFromTheFloor.valueTenths()).isEqualTo(350);
        assertThat(carriedFromTheFloor.lastClosingChanges()).containsExactly(closing);
        assertThat(carriedFromTheFloor.recentChanges()).containsExactly(older);
        assertThat(carriedFromAbove.valueTenths()).isEqualTo(351);
        assertThat(carriedFromAbove.lastClosingChanges()).containsExactly(closing);
        assertThat(carriedFromAbove.recentChanges()).containsExactly(older);
    }

    @Test
    void theConfirmationMovesThePreviousLastClosingAmongTheRecentChangesAndTrimsThem() {
        ApprovalChange closing = change(ApprovalReason.RELEGATION, -150);
        List<ApprovalChange> recent = sixChangesNamedByDelta();
        ManagementApproval atTheEnd = approval(200, 0, 0, -150, List.of(closing), recent);

        ManagementApproval carried = atTheEnd.carriedToNextSeason(profile);

        assertThat(carried.lastClosingChanges()).containsExactly(confirmation(150, "35"));
        assertThat(carried.recentChanges()).hasSize(6);
        assertThat(carried.recentChanges()).endsWith(closing);
        assertThat(carried.recentChanges()).doesNotContain(recent.get(0));
    }

    @Test
    void theConfirmationResetsTheStreaks() {
        ManagementApproval atTheEnd = approval(100, 0, 3, 0, List.of(), List.of());

        ManagementApproval carried = atTheEnd.carriedToNextSeason(profile);

        assertThat(carried.winningStreak()).isZero();
        assertThat(carried.losingStreak()).isZero();
    }

    @Test
    void aProfileWithAnotherFloorChangesTheConfirmation() {
        ApprovalScaleProfile scale = new ApprovalScaleProfile(500, 0, 1000, 100, List.of(200, 400, 600, 800), 6, 500);
        ManagementProfile higherFloor = new ManagementProfile(scale, profile.matchImpact(),
                profile.standingsImpact(), profile.streak(), profile.milestones());
        ManagementApproval atTheEnd = approval(400, 0, 0, 0, List.of(), List.of());

        ManagementApproval carried = atTheEnd.carriedToNextSeason(higherFloor);

        assertThat(carried.valueTenths()).isEqualTo(500);
        assertThat(carried.lastClosingChanges()).containsExactly(confirmation(100, "50"));
    }

    @Test
    void aNegativeValueIsRejected() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> approval(-1, 0, 0, 0, List.of(), List.of()))
                .withMessageContaining("approval value");
    }

    @Test
    void aNegativeWinningStreakIsRejected() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> approval(500, -1, 0, 0, List.of(), List.of()))
                .withMessageContaining("winning streak");
    }

    @Test
    void aNegativeLosingStreakIsRejected() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> approval(500, 0, -1, 0, List.of(), List.of()))
                .withMessageContaining("losing streak");
    }

    @Test
    void winningAndLosingStreaksRunningTogetherAreRejected() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> approval(500, 1, 1, 0, List.of(), List.of()))
                .withMessageContaining("must not both be running");
    }

    @Test
    void anAppliedTotalWithoutChangesIsRejected() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> approval(500, 0, 0, 10, List.of(), List.of()))
                .withMessageContaining("applied total must be zero");
    }

    @Test
    void aNullChangeInTheLastClosingIsRejected() {
        List<ApprovalChange> withNull = Arrays.asList((ApprovalChange) null);

        assertThatNullPointerException()
                .isThrownBy(() -> approval(500, 0, 0, 0, withNull, List.of()));
    }

    @Test
    void aNullChangeInTheRecentChangesIsRejected() {
        List<ApprovalChange> withNull = Arrays.asList((ApprovalChange) null);

        assertThatNullPointerException()
                .isThrownBy(() -> approval(500, 0, 0, 0, List.of(), withNull));
    }

    @Test
    void theListsAreCopied() {
        ApprovalChange recent = change(ApprovalReason.MATCH_WON, 27);
        List<ApprovalChange> closing = new ArrayList<>(List.of(recent));
        List<ApprovalChange> older = new ArrayList<>(List.of(recent));
        ManagementApproval approval = approval(500, 0, 0, 27, closing, older);

        closing.clear();
        older.clear();

        assertThat(approval.lastClosingChanges()).hasSize(1);
        assertThat(approval.recentChanges()).hasSize(1);
    }

    private static ApprovalChange confirmation(int deltaTenths, String floorPoints) {
        return new ApprovalChange(ApprovalReason.SEASON_CONFIRMATION, deltaTenths, List.of(floorPoints));
    }

    private static List<ApprovalChange> sixChangesNamedByDelta() {
        return List.of(change(ApprovalReason.MATCH_WON, 11), change(ApprovalReason.MATCH_WON, 12),
                change(ApprovalReason.MATCH_WON, 13), change(ApprovalReason.MATCH_WON, 14),
                change(ApprovalReason.MATCH_WON, 15), change(ApprovalReason.MATCH_WON, 16));
    }

    private static ApprovalChange change(ApprovalReason reason, int deltaTenths) {
        return new ApprovalChange(reason, deltaTenths, List.of());
    }

    private static ManagementApproval approval(int valueTenths, int winningStreak, int losingStreak,
            int appliedTenths, List<ApprovalChange> lastClosing, List<ApprovalChange> recent) {
        return new ManagementApproval(valueTenths, winningStreak, losingStreak, appliedTenths, lastClosing, recent);
    }
}
