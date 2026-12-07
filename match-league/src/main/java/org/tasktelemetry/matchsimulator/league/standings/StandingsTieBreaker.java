package org.tasktelemetry.matchsimulator.league.standings;

import java.util.Comparator;
import java.util.List;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.league.seed.SeedMixer;

public final class StandingsTieBreaker {

    public List<StandingsRow> order(List<StandingsRow> rows, long seed) {
        Objects.requireNonNull(rows, "rows to order must not be null");
        Comparator<StandingsRow> byPoints = Comparator.comparingInt(StandingsRow::points).reversed();
        Comparator<StandingsRow> byGoalDifference = Comparator.comparingInt(StandingsRow::goalDifference).reversed();
        Comparator<StandingsRow> byGoalsFor = Comparator.comparingInt(StandingsRow::goalsFor).reversed();
        Comparator<StandingsRow> byLot = Comparator.comparingLong(row -> lotKeyOf(row, seed));
        Comparator<StandingsRow> byName = Comparator.comparing(StandingsRow::teamName);
        Comparator<StandingsRow> standingsOrder = byPoints
                .thenComparing(byGoalDifference)
                .thenComparing(byGoalsFor)
                .thenComparing(byLot)
                .thenComparing(byName);
        return rows.stream()
                .sorted(standingsOrder)
                .toList();
    }

    private long lotKeyOf(StandingsRow row, long seed) {
        String teamName = row.teamName();
        long nameKey = SeedMixer.ofText(teamName);
        return SeedMixer.mix(seed, nameKey);
    }
}
