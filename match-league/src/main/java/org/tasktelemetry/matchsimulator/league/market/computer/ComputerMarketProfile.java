package org.tasktelemetry.matchsimulator.league.market.computer;

import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.engine.team.Role;

public record ComputerMarketProfile(
        int turnEveryRounds,
        int reservePercentOfPayroll,
        int maximumListingsPerClub,
        Map<Role, Integer> startersByRole,
        List<Integer> replacementSalaryThousandsBySeries) {

    public ComputerMarketProfile {
        Objects.requireNonNull(startersByRole, "starters by role must not be null");
        Objects.requireNonNull(replacementSalaryThousandsBySeries,
                "replacement salary by series must not be null");
        requirePositive("turn every rounds", turnEveryRounds);
        requirePositive("maximum listings per club", maximumListingsPerClub);
        requireNotNegative("reserve percent of payroll", reservePercentOfPayroll);
        startersByRole = positiveCopyOfEveryRole(startersByRole);
        replacementSalaryThousandsBySeries = positiveListCopy(replacementSalaryThousandsBySeries);
    }

    private static void requirePositive(String name, int value) {
        if (value <= 0) {
            throw new IllegalArgumentException(name + " must be positive, found " + value);
        }
    }

    private static void requireNotNegative(String name, int value) {
        if (value < 0) {
            throw new IllegalArgumentException(name + " must not be negative, found " + value);
        }
    }

    private static Map<Role, Integer> positiveCopyOfEveryRole(Map<Role, Integer> startersByRole) {
        for (Role role : Role.values()) {
            if (!startersByRole.containsKey(role)) {
                throw new IllegalArgumentException("starters by role must have a value for " + role);
            }
            int starters = startersByRole.get(role);
            requirePositive("starters of " + role, starters);
        }
        Map<Role, Integer> copy = new EnumMap<>(Role.class);
        copy.putAll(startersByRole);
        return Collections.unmodifiableMap(copy);
    }

    private static List<Integer> positiveListCopy(List<Integer> values) {
        if (values.isEmpty()) {
            throw new IllegalArgumentException("replacement salary by series must not be empty");
        }
        for (int value : values) {
            requirePositive("replacement salary", value);
        }
        return List.copyOf(values);
    }
}
