package org.tasktelemetry.matchsimulator.league.model;

import java.util.List;
import java.util.Objects;

public record LeagueGroup(String division, int index, List<LeagueTeam> teams, SeasonCalendar calendar) {

    public LeagueGroup {
        Objects.requireNonNull(division, "group division must not be null");
        Objects.requireNonNull(teams, "group teams must not be null");
        Objects.requireNonNull(calendar, "group calendar must not be null");
        requireDivisionNotBlank(division);
        requireIndexFromOne(index);
        teams = List.copyOf(teams);
    }

    public String groupId() {
        return division + "-" + index;
    }

    public List<String> teamNames() {
        return teams.stream()
                .map(LeagueTeam::name)
                .toList();
    }

    private static void requireDivisionNotBlank(String division) {
        if (division.isBlank()) {
            throw new IllegalArgumentException("group division must not be blank");
        }
    }

    private static void requireIndexFromOne(int index) {
        if (index < 1) {
            throw new IllegalArgumentException("group index starts from 1, was " + index);
        }
    }
}
