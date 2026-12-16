package org.tasktelemetry.matchsimulator.league.management;

import java.util.List;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.league.economy.LeagueEconomy;
import org.tasktelemetry.matchsimulator.league.model.PlayerId;
import org.tasktelemetry.matchsimulator.league.model.Season;

public final class FinancesApprovalRule {

    private static final List<ApprovalChange> NO_CHANGES = List.of();

    private final FinancesImpactProfile profile;

    public FinancesApprovalRule(FinancesImpactProfile profile) {
        this.profile = Objects.requireNonNull(profile, "finances impact profile must not be null");
    }

    public List<ApprovalChange> ofFinances(Season season, String userTeam) {
        Objects.requireNonNull(season, "season must not be null");
        Objects.requireNonNull(userTeam, "user team must not be null");
        LeagueEconomy economy = season.economy();
        int closedRounds = season.closedRoundCount();
        if (!economy.isOpen() || !profile.isReviewRound(closedRounds)) {
            return NO_CHANGES;
        }
        int balanceThousands = economy.account(userTeam).balanceThousands();
        List<PlayerId> userPlayerIds = season.league().teamNamed(userTeam).playerIds();
        int payrollThousands = economy.contracts().payrollOf(userPlayerIds);
        int thresholdThousands = profile.lowThresholdThousandsOf(payrollThousands);
        List<String> arguments = argumentsOf(balanceThousands, thresholdThousands);
        return changesOf(balanceThousands, thresholdThousands, arguments);
    }

    private List<ApprovalChange> changesOf(int balanceThousands, int thresholdThousands, List<String> arguments) {
        if (balanceThousands < 0) {
            return singleChange(ApprovalReason.FINANCES_NEGATIVE, profile.negativeTenths(), arguments);
        }
        if (balanceThousands < thresholdThousands) {
            return singleChange(ApprovalReason.FINANCES_LOW, profile.lowTenths(), arguments);
        }
        return NO_CHANGES;
    }

    private List<ApprovalChange> singleChange(ApprovalReason reason, int deltaTenths, List<String> arguments) {
        ApprovalChange change = new ApprovalChange(reason, deltaTenths, arguments);
        return List.of(change);
    }

    private List<String> argumentsOf(int balanceThousands, int thresholdThousands) {
        String balanceText = String.valueOf(balanceThousands);
        String thresholdText = String.valueOf(thresholdThousands);
        return List.of(balanceText, thresholdText);
    }
}
