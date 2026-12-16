package org.tasktelemetry.matchsimulator.calibration.league;

import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.engine.team.Role;

public record ClubRosterFigures(List<Integer> sizes, int belowMinimumSnapshots,
        Map<Role, Integer> belowMinimumByRole, Map<Role, Integer> underTargetByRole, List<Integer> recoveryRounds,
        int unrecoveredSpells) {

    public ClubRosterFigures {
        Objects.requireNonNull(sizes, "sizes must not be null");
        Objects.requireNonNull(belowMinimumByRole, "below minimum by role must not be null");
        Objects.requireNonNull(underTargetByRole, "under target by role must not be null");
        Objects.requireNonNull(recoveryRounds, "recovery rounds must not be null");
        sizes = List.copyOf(sizes);
        belowMinimumByRole = copyOf(belowMinimumByRole);
        underTargetByRole = copyOf(underTargetByRole);
        recoveryRounds = List.copyOf(recoveryRounds);
    }

    public int snapshots() {
        return sizes.size();
    }

    private static Map<Role, Integer> copyOf(Map<Role, Integer> source) {
        Map<Role, Integer> copy = new EnumMap<>(Role.class);
        copy.putAll(source);
        return Collections.unmodifiableMap(copy);
    }
}
