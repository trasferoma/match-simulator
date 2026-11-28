package org.tasktelemetry.matchsimulator.dugout;

import java.util.List;

public record RosterSection(RosterKind kind, String title, List<RosterRow> rows) {

    public RosterSection {
        rows = List.copyOf(rows);
    }
}
