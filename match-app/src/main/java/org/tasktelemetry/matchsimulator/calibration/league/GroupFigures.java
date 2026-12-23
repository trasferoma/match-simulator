package org.tasktelemetry.matchsimulator.calibration.league;

import java.util.IntSummaryStatistics;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.function.ToIntFunction;

public record GroupFigures(ClubGroup group, List<ClubSeasonFigures> rows) {

    private static final String BALANCES = "  saldo a inizio stagione (mila): media %d, minimo %d, massimo %d;"
            + " a fine stagione: media %d, minimo %d, massimo %d; risultato medio di una stagione %d%n";
    private static final String INCOME = "  entrate (mila): quota della serie %d, incassi %d (%.1f%% delle entrate);"
            + " monte stipendi %d (%.1f%% delle entrate)%n";
    private static final String CONTRACTS = "  contratti in scadenza %.1f%%; rinnovi %d, uscite per scadenza %d,"
            + " altre uscite (ritiri) %d%n";
    private static final String RED = "  club in rosso a fine stagione: %d (%.1f%%); deriva in rosso da %d stagioni:"
            + " %d club; surplus crescente da %d stagioni: %d club%n";
    private static final String OPENING = "%s: %d club, contratti da 1 anno %.1f%%, monte stipendi medio %.0f mila,"
            + " saldo medio dopo gli stipendi %.0f mila%n";
    private static final String HEADER = "%s: %d club-stagioni%n";
    private static final double PERCENT = 100.0;

    public GroupFigures {
        Objects.requireNonNull(group, "group must not be null");
        Objects.requireNonNull(rows, "rows must not be null");
        rows = List.copyOf(rows);
    }

    public int clubSeasons() {
        return rows.size();
    }

    public long redCount() {
        return rows.stream()
                .filter(ClubSeasonFigures::closesInRed)
                .count();
    }

    public double redShare() {
        return (double) redCount() / clubSeasons();
    }

    public double payrollShare() {
        return ratioOfSums(ClubSeasonFigures::payrollThousands, ClubSeasonFigures::incomeThousands);
    }

    public double gateShare() {
        return ratioOfSums(ClubSeasonFigures::gateIncomeThousands, ClubSeasonFigures::incomeThousands);
    }

    public double expiringShare() {
        return ratioOfSums(ClubSeasonFigures::expiringCount, ClubSeasonFigures::contractCount);
    }

    public List<Replacement> replacements() {
        return rows.stream()
                .flatMap(row -> row.turnover().replacements().stream())
                .toList();
    }

    public String renderSteady(DriftCount drift, int driftSeasons, int highPayrollPercent) {
        String label = group.label();
        int clubSeasons = clubSeasons();
        String header = String.format(Locale.ROOT, HEADER, label, clubSeasons);
        String balances = renderBalances();
        String income = renderIncome();
        String payrollTail = renderPayrollTail(highPayrollPercent);
        String contracts = renderContracts();
        String red = renderRed(drift, driftSeasons);
        return header + balances + income + payrollTail + contracts + red;
    }

    public String renderOpening() {
        double expiringPercent = expiringShare() * PERCENT;
        double meanOpening = meanOf(ClubSeasonFigures::openingBalanceThousands);
        double meanPayroll = meanOf(ClubSeasonFigures::payrollThousands);
        String label = group.label();
        int clubSeasons = clubSeasons();
        return String.format(Locale.ROOT, OPENING, label, clubSeasons, expiringPercent, meanPayroll, meanOpening);
    }

    private String renderBalances() {
        IntSummaryStatistics opening = statisticsOf(ClubSeasonFigures::openingBalanceThousands);
        IntSummaryStatistics closing = statisticsOf(ClubSeasonFigures::closingBalanceThousands);
        double meanNetResult = meanOf(ClubSeasonFigures::netResultThousands);
        long meanNet = Math.round(meanNetResult);
        long meanOpening = Math.round(opening.getAverage());
        long meanClosing = Math.round(closing.getAverage());
        return String.format(Locale.ROOT, BALANCES, meanOpening, opening.getMin(), opening.getMax(), meanClosing,
                closing.getMin(), closing.getMax(), meanNet);
    }

    private String renderIncome() {
        long meanSeries = roundedMeanOf(ClubSeasonFigures::seriesIncomeThousands);
        long meanGate = roundedMeanOf(ClubSeasonFigures::gateIncomeThousands);
        long meanPayroll = roundedMeanOf(ClubSeasonFigures::payrollThousands);
        double gatePercent = gateShare() * PERCENT;
        double payrollPercent = payrollShare() * PERCENT;
        return String.format(Locale.ROOT, INCOME, meanSeries, meanGate, gatePercent, meanPayroll, payrollPercent);
    }

    private String renderPayrollTail(int highPayrollPercent) {
        PayrollTail tail = new PayrollTail(rows, highPayrollPercent);
        return tail.render();
    }

    private String renderContracts() {
        double expiringPercent = expiringShare() * PERCENT;
        int renewed = sumOf(ClubSeasonFigures::renewedCount);
        int expired = sumOf(row -> row.turnover().expiredLeavers());
        int others = sumOf(row -> row.turnover().otherLeavers());
        return String.format(Locale.ROOT, CONTRACTS, expiringPercent, renewed, expired, others);
    }

    private String renderRed(DriftCount drift, int driftSeasons) {
        double redPercent = redShare() * PERCENT;
        long redCount = redCount();
        return String.format(Locale.ROOT, RED, redCount, redPercent, driftSeasons, drift.redDriftClubs(),
                driftSeasons, drift.surplusGrowthClubs());
    }

    private IntSummaryStatistics statisticsOf(ToIntFunction<ClubSeasonFigures> value) {
        return rows.stream()
                .mapToInt(value)
                .summaryStatistics();
    }

    private long roundedMeanOf(ToIntFunction<ClubSeasonFigures> value) {
        double mean = meanOf(value);
        return Math.round(mean);
    }

    private double meanOf(ToIntFunction<ClubSeasonFigures> value) {
        return (double) sumOf(value) / clubSeasons();
    }

    private double ratioOfSums(ToIntFunction<ClubSeasonFigures> numerator,
            ToIntFunction<ClubSeasonFigures> denominator) {
        return (double) sumOf(numerator) / sumOf(denominator);
    }

    private int sumOf(ToIntFunction<ClubSeasonFigures> value) {
        return rows.stream()
                .mapToInt(value)
                .sum();
    }
}
