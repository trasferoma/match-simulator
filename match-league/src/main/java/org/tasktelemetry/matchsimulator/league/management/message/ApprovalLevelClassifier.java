package org.tasktelemetry.matchsimulator.league.management.message;

import java.util.Objects;

import org.tasktelemetry.matchsimulator.league.management.ApprovalBand;
import org.tasktelemetry.matchsimulator.league.management.ManagementApproval;
import org.tasktelemetry.matchsimulator.league.management.ManagementProfile;

public final class ApprovalLevelClassifier {

    private final ManagementProfile profile;
    private final ClosingSwingProfile swing;

    public ApprovalLevelClassifier(ManagementProfile profile, ClosingSwingProfile swing) {
        this.profile = Objects.requireNonNull(profile, "management profile must not be null");
        this.swing = Objects.requireNonNull(swing, "closing swing profile must not be null");
    }

    ApprovalLevel levelBeforeTheLastClosing(ManagementApproval approval) {
        int valueBeforeTenths = approval.valueTenths() - approval.lastClosingAppliedTenths();
        ApprovalBand band = profile.bandOf(valueBeforeTenths);
        ApprovalBand firstHighBand = swing.firstHighBand();
        ApprovalBand firstMediumBand = swing.firstMediumBand();
        if (band.compareTo(firstHighBand) >= 0) {
            return ApprovalLevel.HIGH;
        }
        if (band.compareTo(firstMediumBand) >= 0) {
            return ApprovalLevel.MEDIUM;
        }
        return ApprovalLevel.LOW;
    }
}
