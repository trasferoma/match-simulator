package org.tasktelemetry.matchsimulator.league.standings;

import java.util.List;
import java.util.Objects;

public record Standings(List<StandingsRow> rows) {

    public Standings {
        Objects.requireNonNull(rows, "standings rows must not be null");
        rows = List.copyOf(rows);
    }
}
