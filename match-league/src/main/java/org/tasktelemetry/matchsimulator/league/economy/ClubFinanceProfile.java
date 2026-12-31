package org.tasktelemetry.matchsimulator.league.economy;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.league.model.TeamTier;

public record ClubFinanceProfile(
        Map<TeamTier, ClubSize> sizeByTier,
        Map<ClubSize, Integer> openingMarginPercentBySize,
        List<Integer> seriesShareBySeriesRank,
        List<Map<ClubSize, Double>> sizeMultiplierBySeriesRank,
        int keptMovements,
        int cashCapPercentOfPayroll) {

    private static final int PERCENT = 100;

    public ClubFinanceProfile {
        Objects.requireNonNull(sizeByTier, "size by tier must not be null");
        Objects.requireNonNull(openingMarginPercentBySize, "opening margin by size must not be null");
        Objects.requireNonNull(seriesShareBySeriesRank, "series share by series rank must not be null");
        Objects.requireNonNull(sizeMultiplierBySeriesRank, "size multiplier by series rank must not be null");
        ProfileValueUtility.requireEveryKey("size by tier", TeamTier.class, sizeByTier);
        ProfileValueUtility.requireEveryKey("opening margin by size", ClubSize.class, openingMarginPercentBySize);
        Collection<Integer> openingMargins = openingMarginPercentBySize.values();
        ProfileValueUtility.requireAllPositive("opening margin percent", openingMargins);
        seriesShareBySeriesRank = ProfileValueUtility.positiveListCopy("series share", seriesShareBySeriesRank);
        sizeMultiplierBySeriesRank = validMultipliersCopy(sizeMultiplierBySeriesRank);
        ProfileValueUtility.requirePositive("kept movements", keptMovements);
        ProfileValueUtility.requirePositive("cash cap percent of payroll", cashCapPercentOfPayroll);
        sizeByTier = ProfileValueUtility.unmodifiableCopy(TeamTier.class, sizeByTier);
        openingMarginPercentBySize = ProfileValueUtility.unmodifiableCopy(ClubSize.class,
                openingMarginPercentBySize);
    }

    public ClubSize sizeOf(TeamTier tier) {
        Objects.requireNonNull(tier, "team tier must not be null");
        return sizeByTier.get(tier);
    }

    public int openingMarginPercentOf(ClubSize size) {
        Objects.requireNonNull(size, "club size must not be null");
        return openingMarginPercentBySize.get(size);
    }

    public double multiplierOf(int seriesRank, ClubSize size) {
        Objects.requireNonNull(size, "club size must not be null");
        Map<ClubSize, Double> multiplierBySize = ProfileValueUtility.valueOfSeries(sizeMultiplierBySeriesRank,
                seriesRank);
        return multiplierBySize.get(size);
    }

    public int seriesShareOf(int seriesRank) {
        return ProfileValueUtility.valueOfSeries(seriesShareBySeriesRank, seriesRank);
    }

    public int seriesIncomeOf(int seriesRank, ClubSize size) {
        int share = seriesShareOf(seriesRank);
        double multiplier = multiplierOf(seriesRank, size);
        long income = Math.round(share * multiplier);
        return Math.toIntExact(income);
    }

    public int cashKeptOf(int balanceThousands, int payrollThousands, int seriesIncomeThousands) {
        int payrollShare = payrollShareOf(payrollThousands);
        int shareLeftAfterTheSalaries = seriesIncomeThousands - payrollThousands;
        int cashCap = Math.max(payrollShare, shareLeftAfterTheSalaries);
        return Math.min(balanceThousands, cashCap);
    }

    private int payrollShareOf(int payrollThousands) {
        long scaledPayroll = (long) payrollThousands * cashCapPercentOfPayroll;
        return Math.toIntExact(scaledPayroll / PERCENT);
    }

    private static List<Map<ClubSize, Double>> validMultipliersCopy(List<Map<ClubSize, Double>> multipliers) {
        ProfileValueUtility.requireNotEmpty("size multiplier by series rank", multipliers);
        return multipliers.stream()
                .map(ClubFinanceProfile::validMultipliersOfOneSeries)
                .toList();
    }

    private static Map<ClubSize, Double> validMultipliersOfOneSeries(Map<ClubSize, Double> multipliers) {
        Objects.requireNonNull(multipliers, "size multiplier of a series must not be null");
        ProfileValueUtility.requireEveryKey("size multiplier", ClubSize.class, multipliers);
        requireAllMultipliersPositive(multipliers);
        return ProfileValueUtility.unmodifiableCopy(ClubSize.class, multipliers);
    }

    private static void requireAllMultipliersPositive(Map<ClubSize, Double> multipliers) {
        for (double multiplier : multipliers.values()) {
            ProfileValueUtility.requirePositive("size multiplier", multiplier);
        }
    }
}
