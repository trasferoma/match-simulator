package org.tasktelemetry.matchsimulator.league.history;

import java.util.List;
import java.util.Objects;

public record GroupTable(String division, int groupIndex, List<String> teamsInFinishingOrder) {

    private static final int FIRST_GROUP_INDEX = 1;

    public GroupTable {
        Objects.requireNonNull(division, "table division must not be null");
        Objects.requireNonNull(teamsInFinishingOrder, "table teams must not be null");
        requireDivisionNotBlank(division);
        requireIndexFromOne(groupIndex);
        teamsInFinishingOrder = List.copyOf(teamsInFinishingOrder);
    }

    private static void requireDivisionNotBlank(String division) {
        if (division.isBlank()) {
            throw new IllegalArgumentException("table division must not be blank");
        }
    }

    private static void requireIndexFromOne(int groupIndex) {
        if (groupIndex < FIRST_GROUP_INDEX) {
            throw new IllegalArgumentException("table group index starts from " + FIRST_GROUP_INDEX + ", was "
                    + groupIndex);
        }
    }
}
