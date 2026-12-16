package org.tasktelemetry.matchsimulator.calibration.league;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.function.ToDoubleFunction;

public record WealthFigures(int seasonNumber, List<ClubMarketRow> richest, List<ClubMarketRow> poorest) {

    private static final String LINE = "  stagione %d: più ricchi saldo medio %.0f mila e livello rosa %.3f;"
            + " più poveri saldo medio %.0f mila e livello rosa %.3f; distanza di saldo %.0f mila%n";

    public WealthFigures {
        Objects.requireNonNull(richest, "richest rows must not be null");
        Objects.requireNonNull(poorest, "poorest rows must not be null");
        richest = List.copyOf(richest);
        poorest = List.copyOf(poorest);
    }

    public double balanceDistance() {
        return meanBalanceOf(richest) - meanBalanceOf(poorest);
    }

    public String render() {
        double richestBalance = meanBalanceOf(richest);
        double richestLevel = meanOf(richest, ClubMarketRow::meanLevel);
        double poorestBalance = meanBalanceOf(poorest);
        double poorestLevel = meanOf(poorest, ClubMarketRow::meanLevel);
        double distance = balanceDistance();
        return String.format(Locale.ROOT, LINE, seasonNumber, richestBalance, richestLevel, poorestBalance,
                poorestLevel, distance);
    }

    private double meanBalanceOf(List<ClubMarketRow> rows) {
        return meanOf(rows, row -> row.accounts().closingBalanceThousands());
    }

    private double meanOf(List<ClubMarketRow> rows, ToDoubleFunction<ClubMarketRow> value) {
        return rows.stream()
                .mapToDouble(value)
                .average()
                .orElse(0);
    }
}
