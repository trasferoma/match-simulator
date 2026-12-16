package org.tasktelemetry.matchsimulator.calibration.league;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.StringJoiner;
import java.util.function.Function;
import java.util.function.ToIntFunction;

import org.tasktelemetry.matchsimulator.engine.team.Role;

public record RosterShapeFigures(ClubGroup group, List<ClubMarketRow> rows) {

    private static final String LINE = "  %s: %d club-stagioni, %d rilevazioni; rose sotto il minimo %.1f%% delle"
            + " rilevazioni; reparti sotto il minimo %s; reparti sotto l'obiettivo %s; ritorni sopra il minimo %d"
            + " (in media %.1f giornate, al massimo %d), ancora sotto a fine stagione %d; sostituti a stagione"
            + " per club %.2f%n";
    private static final String ROLE_SHARE = "%s %.1f%%";
    private static final double PERCENT = 100.0;

    public RosterShapeFigures {
        Objects.requireNonNull(group, "group must not be null");
        Objects.requireNonNull(rows, "rows must not be null");
        rows = List.copyOf(rows);
    }

    public int snapshots() {
        return rows.stream()
                .mapToInt(row -> row.roster().snapshots())
                .sum();
    }

    public String render() {
        int snapshots = snapshots();
        int belowMinimum = sumOf(row -> row.roster().belowMinimumSnapshots());
        double belowMinimumPercent = (double) belowMinimum / snapshots * PERCENT;
        String belowByRole = roleSharesOf(ClubRosterFigures::belowMinimumByRole);
        String underTargetByRole = roleSharesOf(ClubRosterFigures::underTargetByRole);
        List<Integer> recoveries = recoveriesOf();
        double meanRecovery = recoveries.stream()
                .mapToInt(Integer::intValue)
                .average()
                .orElse(0);
        int longestRecovery = recoveries.stream()
                .mapToInt(Integer::intValue)
                .max()
                .orElse(0);
        int unrecovered = sumOf(row -> row.roster().unrecoveredSpells());
        double meanSubstitutes = (double) sumOf(ClubMarketRow::substitutes) / rows.size();
        String label = group.label();
        return String.format(Locale.ROOT, LINE, label, rows.size(), snapshots, belowMinimumPercent,
                belowByRole, underTargetByRole, recoveries.size(), meanRecovery, longestRecovery, unrecovered,
                meanSubstitutes);
    }

    private List<Integer> recoveriesOf() {
        return rows.stream()
                .flatMap(row -> row.roster().recoveryRounds().stream())
                .toList();
    }

    private String roleSharesOf(Function<ClubRosterFigures, Map<Role, Integer>> source) {
        int snapshots = snapshots();
        StringJoiner shares = new StringJoiner(", ", "[", "]");
        for (Role role : Role.values()) {
            int count = sumOf(row -> source.apply(row.roster()).getOrDefault(role, 0));
            double percent = (double) count / snapshots * PERCENT;
            String share = String.format(Locale.ROOT, ROLE_SHARE, role.name(), percent);
            shares.add(share);
        }
        return shares.toString();
    }

    private int sumOf(ToIntFunction<ClubMarketRow> value) {
        return rows.stream()
                .mapToInt(value)
                .sum();
    }
}
