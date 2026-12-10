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

    private Season finishedSeasonWithTheUser(ManagementApproval approval) {
        League league = FinishedSeasons.twoSeriesLeague("a1");
        Season finished = FinishedSeasons.withoutCup(league);
        finished.recordManagementApproval(approval);
        return finished;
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
