package org.tasktelemetry.matchsimulator.league.management;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.tasktelemetry.matchsimulator.league.management.ManagementSeasons.ALPHA;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.league.model.PlayerId;
import org.tasktelemetry.matchsimulator.league.model.Season;

class FinancesApprovalRuleTest {

    private static final int SALARY = 100;

    private final FinancesImpactProfile impact = ManagementProfile.defaults().financesImpact();
    private final FinancesApprovalRule rule = new FinancesApprovalRule(impact);

    @Test
    void aBalanceBelowTenPercentOfThePayrollOnTheFifthRoundLowersTheApprovalByThreePoints() {
        Season season = FinancesSeasons.afterRoundsWithBalance(5, 0);
        int threshold = thresholdOf(season);

        FinancesSeasons.forceBalance(season, threshold - 1);
        List<ApprovalChange> changes = rule.ofFinances(season, ALPHA);

        assertThat(changes).hasSize(1);
        assertThat(changes.get(0).reason()).isEqualTo(ApprovalReason.FINANCES_LOW);
        assertThat(changes.get(0).deltaTenths()).isEqualTo(-30);
    }

    @Test
    void aBalanceBelowZeroOnTheFifthRoundLowersTheApprovalByEightPoints() {
        Season season = FinancesSeasons.afterRoundsWithBalance(5, -1);

        List<ApprovalChange> changes = rule.ofFinances(season, ALPHA);

        assertThat(changes).hasSize(1);
        assertThat(changes.get(0).reason()).isEqualTo(ApprovalReason.FINANCES_NEGATIVE);
        assertThat(changes.get(0).deltaTenths()).isEqualTo(-80);
    }

    @Test
    void aBalanceOnTheThresholdIsEnough() {
        Season season = FinancesSeasons.afterRoundsWithBalance(5, 0);
        int threshold = thresholdOf(season);

        FinancesSeasons.forceBalance(season, threshold);

        assertThat(rule.ofFinances(season, ALPHA)).isEmpty();
    }

    @Test
    void aBalanceOfZeroIsLowButNotNegative() {
        Season season = FinancesSeasons.afterRoundsWithBalance(5, 0);

        List<ApprovalChange> changes = rule.ofFinances(season, ALPHA);

        assertThat(changes).extracting(ApprovalChange::reason).containsExactly(ApprovalReason.FINANCES_LOW);
    }

    @Test
    void aSufficientBalanceGivesNoChange() {
        Season season = FinancesSeasons.afterRoundsWithBalance(5, 100_000);

        assertThat(rule.ofFinances(season, ALPHA)).isEmpty();
    }

    @Test
    void theArgumentsAreTheBalanceAndTheThresholdInThousandsAsText() {
        Season season = FinancesSeasons.afterRoundsWithBalance(5, -250);
        int threshold = thresholdOf(season);

        List<ApprovalChange> changes = rule.ofFinances(season, ALPHA);

        assertThat(changes.get(0).arguments()).containsExactly("-250", String.valueOf(threshold));
    }

    @Test
    void theThresholdFollowsTheCurrentPayrollOfTheTeam() {
        Season season = FinancesSeasons.afterRoundsWithBalance(5, 0);
        FinancesSeasons.forcePayroll(season, SALARY);
        int payroll = payrollOfAlpha(season);

        List<ApprovalChange> changes = rule.ofFinances(season, ALPHA);

        assertThat(payroll).isPositive();
        assertThat(changes.get(0).arguments()).containsExactly("0", String.valueOf(payroll / 10));
    }

    @Test
    void theThresholdIgnoresTheRenewalsAlreadyAgreed() {
        Season season = FinancesSeasons.afterRoundsWithBalance(5, 0);

        FinancesSeasons.agreeRenewalOfAnExpiringPlayer(season, 900_000);
        int threshold = thresholdOf(season);
        List<ApprovalChange> changes = rule.ofFinances(season, ALPHA);

        assertThat(changes.get(0).arguments().get(1)).isEqualTo(String.valueOf(threshold));
    }

    @Test
    void aBalanceThatWasLowIsLeftAloneOnceItRisesAboveTheThreshold() {
        Season season = FinancesSeasons.afterRoundsWithBalance(5, 0);
        assertThat(rule.ofFinances(season, ALPHA)).hasSize(1);

        FinancesSeasons.forceBalance(season, 100_000);

        assertThat(rule.ofFinances(season, ALPHA)).isEmpty();
    }

    @Test
    void theSixthRoundAndTheRoundsBeforeTheFirstReviewGiveNoChangeEvenWithNegativeFinances() {
        Season afterSix = FinancesSeasons.afterRoundsWithBalance(6, -1);
        Season afterFour = FinancesSeasons.afterRoundsWithBalance(4, -1);
        Season afterNone = FinancesSeasons.afterRoundsWithBalance(0, -1);

        assertThat(rule.ofFinances(afterSix, ALPHA)).isEmpty();
        assertThat(rule.ofFinances(afterFour, ALPHA)).isEmpty();
        assertThat(rule.ofFinances(afterNone, ALPHA)).isEmpty();
    }

    @Test
    void everyMultipleOfTheRhythmIsReviewedAndTheOthersAreNot() {
        FinancesImpactProfile everyTwo = new FinancesImpactProfile(2, 10, -30, -80);
        FinancesApprovalRule everyTwoRule = new FinancesApprovalRule(everyTwo);

        Season afterTwo = FinancesSeasons.afterRoundsWithBalance(2, -1);
        Season afterThree = FinancesSeasons.afterRoundsWithBalance(3, -1);
        Season afterFour = FinancesSeasons.afterRoundsWithBalance(4, -1);

        assertThat(everyTwoRule.ofFinances(afterTwo, ALPHA)).hasSize(1);
        assertThat(everyTwoRule.ofFinances(afterThree, ALPHA)).isEmpty();
        assertThat(everyTwoRule.ofFinances(afterFour, ALPHA)).hasSize(1);
    }

    @Test
    void aSeasonWithoutTheEconomyGivesNoChange() {
        Season season = FinancesSeasons.afterRoundsWithoutEconomy(5);

        assertThat(rule.ofFinances(season, ALPHA)).isEmpty();
    }

    @Test
    void aNullSeasonOrTeamIsRejected() {
        Season season = FinancesSeasons.afterRoundsWithBalance(5, 0);

        assertThatNullPointerException().isThrownBy(() -> rule.ofFinances(null, ALPHA))
                .withMessageContaining("season");
        assertThatNullPointerException().isThrownBy(() -> rule.ofFinances(season, null))
                .withMessageContaining("user team");
        assertThatNullPointerException().isThrownBy(() -> new FinancesApprovalRule(null))
                .withMessageContaining("finances impact profile");
    }

    private int payrollOfAlpha(Season season) {
        List<PlayerId> alphaIds = season.league().teamNamed(ALPHA).playerIds();
        return season.economy().contracts().payrollOf(alphaIds);
    }

    private int thresholdOf(Season season) {
        int payroll = payrollOfAlpha(season);
        return impact.lowThresholdThousandsOf(payroll);
    }
}
