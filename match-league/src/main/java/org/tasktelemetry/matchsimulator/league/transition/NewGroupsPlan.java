package org.tasktelemetry.matchsimulator.league.transition;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

public record NewGroupsPlan(List<PlannedGroup> groups) {

    public NewGroupsPlan {
        Objects.requireNonNull(groups, "new groups must not be null");
        groups = List.copyOf(groups);
        requireNoRepeatedDivision(groups);
        requireNoRepeatedTeam(groups);
    }

    public PlannedGroup groupOf(String division) {
        Objects.requireNonNull(division, "division must not be null");
        return groups.stream()
                .filter(group -> group.division().equals(division))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("no planned group for division " + division));
    }

    private static void requireNoRepeatedDivision(List<PlannedGroup> groups) {
        Set<String> seen = new LinkedHashSet<>();
        for (PlannedGroup group : groups) {
            if (!seen.add(group.division())) {
                throw new IllegalArgumentException("a division has one planned group, repeated: " + group.division());
            }
        }
    }

    private static void requireNoRepeatedTeam(List<PlannedGroup> groups) {
        Set<String> seen = new LinkedHashSet<>();
        for (PlannedGroup group : groups) {
            for (PlannedTeam team : group.teams()) {
                if (!seen.add(team.teamName())) {
                    throw new IllegalArgumentException(
                            "a team appears in one planned group, repeated: " + team.teamName());
                }
            }
        }
    }
}
