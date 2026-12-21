package org.tasktelemetry.matchsimulator.league.management.message;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.tasktelemetry.matchsimulator.league.management.ApprovalBand;
import org.tasktelemetry.matchsimulator.league.management.ApprovalChange;
import org.tasktelemetry.matchsimulator.league.management.ApprovalReason;
import org.tasktelemetry.matchsimulator.league.management.ManagementApproval;
import org.tasktelemetry.matchsimulator.league.management.ManagementProfile;

class ApprovalLevelClassifierTest {

    private static final ManagementProfile PROFILE = ManagementProfile.defaults();
    private static final int MIN_TENTHS = 50;
    private static final ClosingSwingProfile LUKEWARM_AND_SATISFIED = new ClosingSwingProfile(MIN_TENTHS,
            ApprovalBand.LUKEWARM, ApprovalBand.SATISFIED);
    private static final ClosingSwingProfile DISCONTENTED_AND_ENTHUSIASTIC = new ClosingSwingProfile(MIN_TENTHS,
            ApprovalBand.DISCONTENTED, ApprovalBand.ENTHUSIASTIC);

    @ParameterizedTest
    @CsvSource({
        "0, 0, LOW",
        "399, 0, LOW",
        "400, 0, MEDIUM",
        "599, 0, MEDIUM",
        "600, 0, HIGH",
        "1000, 0, HIGH"
    })
    void theLevelFollowsTheApprovalWithTheBoundsInTheUpperLevel(int valueTenths, int appliedTenths,
            ApprovalLevel expected) {
        ApprovalLevelClassifier classifier = new ApprovalLevelClassifier(PROFILE, LUKEWARM_AND_SATISFIED);
        ManagementApproval approval = approvalOf(valueTenths, appliedTenths);

        ApprovalLevel level = classifier.levelBeforeTheLastClosing(approval);

        assertThat(level).isEqualTo(expected);
    }

    @ParameterizedTest
    @CsvSource({
        "450, 100, LOW",
        "350, -100, MEDIUM",
        "650, 100, MEDIUM",
        "550, 100, MEDIUM",
        "700, 100, HIGH",
        "580, -30, HIGH"
    })
    void theLevelIsTheOneBeforeTheLastClosingAndNotTheCurrentValue(int valueTenths, int appliedTenths,
            ApprovalLevel expected) {
        ApprovalLevelClassifier classifier = new ApprovalLevelClassifier(PROFILE, LUKEWARM_AND_SATISFIED);
        ManagementApproval approval = approvalOf(valueTenths, appliedTenths);

        ApprovalLevel level = classifier.levelBeforeTheLastClosing(approval);

        assertThat(level).isEqualTo(expected);
    }

    @ParameterizedTest
    @CsvSource({
        "190, LOW",
        "200, MEDIUM",
        "799, MEDIUM",
        "800, HIGH"
    })
    void theGroupingOfTheBandsComesFromTheClosingSwingProfile(int valueTenths, ApprovalLevel expected) {
        ApprovalLevelClassifier classifier = new ApprovalLevelClassifier(PROFILE, DISCONTENTED_AND_ENTHUSIASTIC);
        ManagementApproval approval = approvalOf(valueTenths, 0);

        ApprovalLevel level = classifier.levelBeforeTheLastClosing(approval);

        assertThat(level).isEqualTo(expected);
    }

    private static ManagementApproval approvalOf(int valueTenths, int appliedTenths) {
        ApprovalChange change = new ApprovalChange(ApprovalReason.MATCH_WON, 10, List.of());
        return new ManagementApproval(valueTenths, 0, 0, appliedTenths, List.of(change), List.of());
    }
}
