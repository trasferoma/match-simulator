package org.tasktelemetry.matchsimulator.league.roster;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.engine.team.Role;

public record RosterLimitsProfile(
        int minimumPlayers,
        int maximumPlayers,
        Map<Role, Integer> minimumByRole,
        Map<Role, Integer> targetByRole) {

    public static final int MINIMUM_GOALKEEPERS = 2;

    public RosterLimitsProfile {
        Objects.requireNonNull(minimumByRole, "minimum by role must not be null");
        Objects.requireNonNull(targetByRole, "target by role must not be null");
        requirePositive("minimum players", minimumPlayers);
        requireMinimumNotAboveMaximum(minimumPlayers, maximumPlayers);
        Map<Role, Integer> minimumCopy = positiveCopyOfEveryRole("minimum by role", minimumByRole);
        Map<Role, Integer> targetCopy = positiveCopyOfEveryRole("target by role", targetByRole);
        requireEnoughGoalkeepers(minimumCopy);
        requireRoleMinimumsWithinMinimumPlayers(minimumCopy, minimumPlayers);
        requireTargetsNotBelowMinimums(minimumCopy, targetCopy);
        minimumByRole = minimumCopy;
        targetByRole = targetCopy;
    }

    private static void requirePositive(String name, int value) {
        if (value <= 0) {
            throw new IllegalArgumentException(name + " must be positive, found " + value);
        }
    }

    private static void requireMinimumNotAboveMaximum(int minimumPlayers, int maximumPlayers) {
        if (minimumPlayers > maximumPlayers) {
            throw new IllegalArgumentException("minimum players " + minimumPlayers
                    + " must not exceed maximum players " + maximumPlayers);
        }
    }

    private static Map<Role, Integer> positiveCopyOfEveryRole(String name, Map<Role, Integer> valueByRole) {
        for (Role role : Role.values()) {
            if (!valueByRole.containsKey(role)) {
                throw new IllegalArgumentException(name + " must have a value for " + role);
            }
            int value = valueByRole.get(role);
            requirePositive(name + " of " + role, value);
        }
        Map<Role, Integer> copy = new EnumMap<>(Role.class);
        copy.putAll(valueByRole);
        return Collections.unmodifiableMap(copy);
    }

    private static void requireEnoughGoalkeepers(Map<Role, Integer> minimumByRole) {
        int goalkeepers = minimumByRole.get(Role.GOALKEEPER);
        if (goalkeepers < MINIMUM_GOALKEEPERS) {
            throw new IllegalArgumentException("minimum goalkeepers must be at least " + MINIMUM_GOALKEEPERS
                    + ", found " + goalkeepers);
        }
    }

    private static void requireRoleMinimumsWithinMinimumPlayers(Map<Role, Integer> minimumByRole,
            int minimumPlayers) {
        int sum = minimumByRole.values().stream()
                .mapToInt(Integer::intValue)
                .sum();
        if (sum > minimumPlayers) {
            throw new IllegalArgumentException("the minimums by role add up to " + sum
                    + ", above the minimum players " + minimumPlayers);
        }
    }

    private static void requireTargetsNotBelowMinimums(Map<Role, Integer> minimumByRole,
            Map<Role, Integer> targetByRole) {
        for (Role role : Role.values()) {
            int minimum = minimumByRole.get(role);
            int target = targetByRole.get(role);
            if (target < minimum) {
                throw new IllegalArgumentException("target of " + role + " is " + target
                        + ", below its minimum " + minimum);
            }
        }
    }
}
