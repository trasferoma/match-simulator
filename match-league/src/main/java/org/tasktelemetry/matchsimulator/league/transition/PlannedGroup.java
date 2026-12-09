package org.tasktelemetry.matchsimulator.league.transition;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

public record PlannedGroup(String division, List<PlannedTeam> teams) {

    public PlannedGroup {
        Objects.requireNonNull(division, "planned group division must not be null");
        Objects.requireNonNull(teams, "planned group teams must not be null");
        teams = List.copyOf(teams);
        requireDivisionNotBlank(division);
        requireAtLeastOneTeam(division, teams);
        requireNoRepeatedTeam(division, teams);
    }

    private static void requireDivisionNotBlank(String division) {
        if (division.isBlank()) {
            throw new IllegalArgumentException("planned group division must not be blank");
        }
    }

    private static void requireAtLeastOneTeam(String division, List<PlannedTeam> teams) {
        if (teams.isEmpty()) {
            throw new IllegalArgumentException("planned group " + division + " must have at least one team");
        }
    }

    private static void requireNoRepeatedTeam(String division, List<PlannedTeam> teams) {
        Set<String> seen = new LinkedHashSet<>();
        for (PlannedTeam team : teams) {
            if (!seen.add(team.teamName())) {
                throw new IllegalArgumentException(
                        "a team appears once in planned group " + division + ", repeated: " + team.teamName());
            }
        }
    }
}
