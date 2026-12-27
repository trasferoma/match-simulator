package org.tasktelemetry.matchsimulator.league.tracking;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

public record TrackedTeams(List<String> names) {

    private static final List<String> NO_NAMES = List.of();
    private static final TrackedTeams NONE = new TrackedTeams(NO_NAMES);

    public TrackedTeams {
        Objects.requireNonNull(names, "tracked team names must not be null");
        requireNamesPresent(names);
        requireNoDuplicates(names);
        names = List.copyOf(names);
    }

    public static TrackedTeams none() {
        return NONE;
    }

    public int size() {
        return names.size();
    }

    public boolean isEmpty() {
        return names.isEmpty();
    }

    public boolean contains(String teamName) {
        return names.contains(teamName);
    }

    public TrackedTeams with(String teamName) {
        if (contains(teamName)) {
            return this;
        }
        List<String> extended = new ArrayList<>(names);
        extended.add(teamName);
        return new TrackedTeams(extended);
    }

    public TrackedTeams without(String teamName) {
        if (!contains(teamName)) {
            return this;
        }
        List<String> reduced = new ArrayList<>(names);
        reduced.remove(teamName);
        return new TrackedTeams(reduced);
    }

    private static void requireNamesPresent(List<String> teamNames) {
        for (String teamName : teamNames) {
            if (teamName == null || teamName.isBlank()) {
                throw new IllegalArgumentException("tracked team names must not be null or blank");
            }
        }
    }

    private static void requireNoDuplicates(List<String> teamNames) {
        Set<String> seen = new LinkedHashSet<>();
        for (String teamName : teamNames) {
            if (!seen.add(teamName)) {
                throw new IllegalArgumentException("tracked team listed twice: " + teamName);
            }
        }
    }
}
