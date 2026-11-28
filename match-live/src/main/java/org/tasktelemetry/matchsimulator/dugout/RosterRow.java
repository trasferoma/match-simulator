package org.tasktelemetry.matchsimulator.dugout;

import java.util.List;

public record RosterRow(int number, String name, String position, String role, List<AttributeValue> attributes,
        String fatigue, String caution, String unavailableReason) {

    public RosterRow {
        attributes = List.copyOf(attributes);
    }
}
