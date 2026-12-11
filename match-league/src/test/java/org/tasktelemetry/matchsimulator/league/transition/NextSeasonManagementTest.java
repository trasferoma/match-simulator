package org.tasktelemetry.matchsimulator.league.transition;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.league.management.ApprovalChange;
import org.tasktelemetry.matchsimulator.league.management.ApprovalReason;
import org.tasktelemetry.matchsimulator.league.management.ManagementApproval;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.Season;

class NextSeasonManagementTest {

    private static final int VALUE_AT_THE_END_TENTHS = 640;
    private static final int APPLIED_TENTHS = 30;
    private static final int VALUE_BELOW_THE_FLOOR_TENTHS = 200;
    private static final int FLOOR_TENTHS = 350;
    private static final int OPENING_TENTHS = 500;

    private final NextSeasonStarter starter = NextSeasonStarter.standard();

    @Test
    void theNextSeasonCarriesTheValueOfTheEndOfTheSeasonWithRunningStreaksResetToZero() {
        Season finished = finishedSeasonWithTheUser(approvalWithRunningWinningStreak());

        Season next = starter.startNextSeason(finished);

        ManagementApproval carried = next.managementApproval();
        assertThat(carried.valueTenths()).isEqualTo(VALUE_AT_THE_END_TENTHS);
        assertThat(carried.winningStreak()).isZero();
        assertThat(carried.losingStreak()).isZero();
    }

    @Test
    void theNextSeasonKeepsTheChangesOfTheLastClosingAndTheRecentOnes() {
        ManagementApproval atTheEnd = approvalWithRunningWinningStreak();
        Season finished = finishedSeasonWithTheUser(atTheEnd);

        Season next = starter.startNextSeason(finished);

        ManagementApproval carried = next.managementApproval();
        assertThat(carried.lastClosingChanges()).isEqualTo(atTheEnd.lastClosingChanges());
        assertThat(carried.lastClosingAppliedTenths()).isEqualTo(APPLIED_TENTHS);
        assertThat(carried.recentChanges()).isEqualTo(atTheEnd.recentChanges());
    }

    @Test
    void theFinishedSeasonKeepsItsApproval() {
        ManagementApproval atTheEnd = approvalWithRunningWinningStreak();
        Season finished = finishedSeasonWithTheUser(atTheEnd);

        starter.startNextSeason(finished);

        assertThat(finished.managementApproval()).isEqualTo(atTheEnd);
        assertThat(finished.managementApproval().winningStreak()).isEqualTo(2);
    }

    @Test
    void aLeagueWithoutTheUserStartsTheNextSeasonWithTheOpeningApproval() {
        League league = FinishedSeasons.twoSeriesLeague(null);
        Season finished = FinishedSeasons.withoutCup(league);

        Season next = starter.startNextSeason(finished);

        assertThat(next.managementApproval()).isEqualTo(ManagementApproval.opening());
    }

    @Test
    void aValueBelowTheFloorStartsTheNextSeasonAtTheFloorWithTheConfirmationAsLastClosing() {
        Season finished = finishedSeasonWithTheUser(approvalBelowTheFloor());

        Season next = starter.startNextSeason(finished);

        ManagementApproval carried = next.managementApproval();
        assertThat(carried.valueTenths()).isEqualTo(FLOOR_TENTHS);
        assertThat(carried.lastClosingAppliedTenths()).isEqualTo(FLOOR_TENTHS - VALUE_BELOW_THE_FLOOR_TENTHS);
        assertThat(carried.lastClosingChanges()).extracting(ApprovalChange::reason)
                .containsExactly(ApprovalReason.SEASON_CONFIRMATION);
        assertThat(carried.lastClosingChanges().get(0).arguments()).containsExactly("35");
    }

    @Test
    void theFinishedSeasonKeepsTheTrueValueEvenWhenTheNextOneIsConfirmed() {
        ManagementApproval belowTheFloor = approvalBelowTheFloor();
        Season finished = finishedSeasonWithTheUser(belowTheFloor);

        starter.startNextSeason(finished);

        assertThat(finished.managementApproval()).isEqualTo(belowTheFloor);
        assertThat(finished.managementApproval().valueTenths()).isEqualTo(VALUE_BELOW_THE_FLOOR_TENTHS);
    }

    @Test
    void aSeasonStartedWithoutThePassageOpensAtTheOpeningValue() {
        League league = FinishedSeasons.twoSeriesLeague("a1");

        Season started = Season.started(league);

        assertThat(started.managementApproval().valueTenths()).isEqualTo(OPENING_TENTHS);
    }

    private Season finishedSeasonWithTheUser(ManagementApproval approval) {
        League league = FinishedSeasons.twoSeriesLeague("a1");
        Season finished = FinishedSeasons.withoutCup(league);
        finished.recordManagementApproval(approval);
        return finished;
    }

    private ManagementApproval approvalBelowTheFloor() {
        ApprovalChange lost = new ApprovalChange(ApprovalReason.MATCH_LOST, -20, List.of("a1", "a2"));
        ApprovalChange relegation = new ApprovalChange(ApprovalReason.RELEGATION, -150, List.of("B"));
        List<ApprovalChange> lastClosing = List.of(relegation);
        return new ManagementApproval(VALUE_BELOW_THE_FLOOR_TENTHS, 0, 1, -150, lastClosing, List.of(lost));
    }

    private ManagementApproval approvalWithRunningWinningStreak() {
        ApprovalChange won = new ApprovalChange(ApprovalReason.MATCH_WON, 20, List.of("a1", "a2"));
        ApprovalChange streak = new ApprovalChange(ApprovalReason.WIN_STREAK, 10, List.of("3"));
        ApprovalChange earlier = new ApprovalChange(ApprovalReason.MATCH_LOST, -15, List.of("a1", "a3"));
        List<ApprovalChange> lastClosing = List.of(won, streak);
        List<ApprovalChange> recent = List.of(earlier, won, streak);
        return new ManagementApproval(VALUE_AT_THE_END_TENTHS, 2, 0, APPLIED_TENTHS, lastClosing, recent);
    }
}
