package org.tasktelemetry.matchsimulator.league.presentation;

import java.util.List;
import java.util.Objects;

public record StandingsBoardView(List<StandingsView> tables, int userTableIndex) {

    public StandingsBoardView {
        Objects.requireNonNull(tables, "standings board tables must not be null");
        tables = List.copyOf(tables);
        requireUserTableAmongTables(tables, userTableIndex);
    }

    private static void requireUserTableAmongTables(List<StandingsView> tables, int userTableIndex) {
        boolean isAmongTables = userTableIndex >= 0 && userTableIndex < tables.size();
        if (!isAmongTables) {
            String message = "user table index must be within the " + tables.size() + " tables, was " + userTableIndex;
            throw new IllegalArgumentException(message);
        }
    }
}
