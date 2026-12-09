package org.tasktelemetry.matchsimulator.calibration.league;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.stream.Collectors;

public record SeasonSummary(
        int seasonNumber,
        long leagueSeed,
        int promoted,
        int relegated,
        List<DivisionStrength> divisionStrengths,
        int strongestSquadCount,
        int strongestInTopDivision,
        String cupWinner,
        String cupWinnerDivision,
        int cupTies,
        int extraTimeTies,
        int penaltyTies) {

    private static final String LINE = "stagione %2d (seme %d): salgono %d, scendono %d | forza media %s"
            + " | delle %d rose piu' forti in serie A: %d | coppa: %s (serie %s) | partite di coppa %d,"
            + " ai supplementari %d, ai rigori %d%n";
    private static final String STRENGTH = "%s %.1f";

    public SeasonSummary {
        Objects.requireNonNull(divisionStrengths, "division strengths must not be null");
        Objects.requireNonNull(cupWinner, "cup winner must not be null");
        Objects.requireNonNull(cupWinnerDivision, "cup winner division must not be null");
        divisionStrengths = List.copyOf(divisionStrengths);
    }

    public String render() {
        String strengths = divisionStrengths.stream()
                .map(strength -> String.format(Locale.ROOT, STRENGTH, strength.division(), strength.strength()))
                .collect(Collectors.joining(", "));
        return String.format(Locale.ROOT, LINE, seasonNumber, leagueSeed, promoted, relegated, strengths,
                strongestSquadCount, strongestInTopDivision, cupWinner, cupWinnerDivision, cupTies,
                extraTimeTies, penaltyTies);
    }
}
