package org.tasktelemetry.matchsimulator.league.presentation;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

import org.tasktelemetry.matchsimulator.league.economy.ClubAccount;
import org.tasktelemetry.matchsimulator.league.economy.ContractBook;
import org.tasktelemetry.matchsimulator.league.economy.FinancialMovement;
import org.tasktelemetry.matchsimulator.league.economy.LeagueEconomy;
import org.tasktelemetry.matchsimulator.league.management.ApprovalChange;
import org.tasktelemetry.matchsimulator.league.management.ApprovalReason;
import org.tasktelemetry.matchsimulator.league.management.FinancesImpactProfile;
import org.tasktelemetry.matchsimulator.league.management.ManagementApproval;
import org.tasktelemetry.matchsimulator.league.management.ManagementProfile;
import org.tasktelemetry.matchsimulator.league.model.PlayerId;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.message.UserMessages;

public final class FinancesPresenter {

    private static final Set<ApprovalReason> FINANCES_REASONS = EnumSet.of(ApprovalReason.FINANCES_LOW,
            ApprovalReason.FINANCES_NEGATIVE);

    private final UserMessages messages;
    private final FinancesImpactProfile impact;
    private final MoneyFormatter moneyFormatter;

    public FinancesPresenter(UserMessages leagueMessages, FinancesImpactProfile impact) {
        this.messages = Objects.requireNonNull(leagueMessages, "league messages must not be null");
        this.impact = Objects.requireNonNull(impact, "finances impact profile must not be null");
        this.moneyFormatter = new MoneyFormatter(leagueMessages);
    }

    public static FinancesPresenter standard(UserMessages leagueMessages) {
        ManagementProfile managementProfile = ManagementProfile.defaults();
        FinancesImpactProfile impact = managementProfile.financesImpact();
        return new FinancesPresenter(leagueMessages, impact);
    }

    public FinancesView viewOf(Season season) {
        Objects.requireNonNull(season, "season must not be null");
        LeagueEconomy economy = openEconomyOf(season);
        String teamName = season.league().userTeamName();
        ClubAccount account = economy.account(teamName);
        ContractBook contracts = economy.contracts();
        List<PlayerId> userPlayerIds = season.league().teamNamed(teamName).playerIds();
        int payroll = contracts.payrollOf(userPlayerIds);
        String title = messages.text(LeagueText.FINANCES_TITLE);
        String balanceLine = describeBalance(account);
        String bandLine = describeBand(account, payroll);
        String payrollLine = describePayroll(payroll);
        String expiringLine = describeExpiring(contracts, userPlayerIds);
        String movementsTitle = messages.text(LeagueText.FINANCES_MOVEMENTS_TITLE);
        List<FinancesLineView> movementLines = describeMovements(account);
        String managementLine = describeManagement(season);
        return new FinancesView(title, balanceLine, bandLine, payrollLine, expiringLine, movementsTitle,
                movementLines, managementLine);
    }

    private LeagueEconomy openEconomyOf(Season season) {
        LeagueEconomy economy = season.economy();
        if (!economy.isOpen()) {
            throw new IllegalStateException("the season has no open economy");
        }
        return economy;
    }

    private String describeBalance(ClubAccount account) {
        String balance = moneyFormatter.format(account.balanceThousands());
        return messages.text(LeagueText.FINANCES_BALANCE_LINE, balance);
    }

    private String describeBand(ClubAccount account, int payroll) {
        int balance = account.balanceThousands();
        int lowThreshold = impact.lowThresholdThousandsOf(payroll);
        LeagueText band = bandOf(balance, lowThreshold);
        return messages.text(band);
    }

    private LeagueText bandOf(int balance, int lowThreshold) {
        if (balance < 0) {
            return LeagueText.FINANCES_BAND_NEGATIVE;
        }
        if (balance < lowThreshold) {
            return LeagueText.FINANCES_BAND_LOW;
        }
        return LeagueText.FINANCES_BAND_HEALTHY;
    }

    private String describePayroll(int payroll) {
        String payrollText = moneyFormatter.format(payroll);
        return messages.text(LeagueText.FINANCES_PAYROLL_LINE, payrollText);
    }

    private String describeExpiring(ContractBook contracts, List<PlayerId> userPlayerIds) {
        long expiring = contracts.entries().entrySet().stream()
                .filter(entry -> userPlayerIds.contains(entry.getKey()))
                .filter(entry -> entry.getValue().isExpiring())
                .count();
        if (expiring == 0) {
            return messages.text(LeagueText.FINANCES_EXPIRING_NONE);
        }
        if (expiring == 1) {
            return messages.text(LeagueText.FINANCES_EXPIRING_ONE);
        }
        return messages.text(LeagueText.FINANCES_EXPIRING_MANY, expiring);
    }

    private List<FinancesLineView> describeMovements(ClubAccount account) {
        List<FinancialMovement> mostRecentFirst = reversedCopyOf(account.movements());
        return mostRecentFirst.stream()
                .map(this::describeMovement)
                .toList();
    }

    private FinancesLineView describeMovement(FinancialMovement movement) {
        Object[] causeArguments = movement.arguments().toArray();
        String cause = messages.text(movement.cause(), causeArguments);
        String amount = moneyFormatter.format(movement.amountThousands());
        String balanceAfter = moneyFormatter.format(movement.balanceAfterThousands());
        return new FinancesLineView(cause, amount, balanceAfter);
    }

    private String describeManagement(Season season) {
        Optional<ApprovalChange> lastChange = lastFinancesChangeOf(season);
        return lastChange
                .map(this::describeFinancesChange)
                .orElseGet(() -> messages.text(LeagueText.FINANCES_NO_MANAGEMENT_LINE));
    }

    private Optional<ApprovalChange> lastFinancesChangeOf(Season season) {
        ManagementApproval approval = season.managementApproval();
        List<ApprovalChange> chronological = new ArrayList<>(approval.recentChanges());
        chronological.addAll(approval.lastClosingChanges());
        List<ApprovalChange> mostRecentFirst = reversedCopyOf(chronological);
        return mostRecentFirst.stream()
                .filter(change -> FINANCES_REASONS.contains(change.reason()))
                .findFirst();
    }

    private <T> List<T> reversedCopyOf(List<T> items) {
        List<T> reversed = new ArrayList<>(items);
        Collections.reverse(reversed);
        return reversed;
    }

    private String describeFinancesChange(ApprovalChange change) {
        Object[] reasonArguments = change.arguments().toArray();
        String reasonText = messages.text(change.reason(), reasonArguments);
        return messages.text(LeagueText.FINANCES_MANAGEMENT_LINE, reasonText);
    }
}
