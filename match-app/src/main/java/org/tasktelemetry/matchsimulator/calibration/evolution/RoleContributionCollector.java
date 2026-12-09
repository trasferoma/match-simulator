package org.tasktelemetry.matchsimulator.calibration.evolution;

import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;

import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.summary.RatingBreakdown;
import org.tasktelemetry.matchsimulator.summary.RatingContribution;

public final class RoleContributionCollector implements Consumer<RatingBreakdown> {

    private static final long NO_SUM = 0L;

    private final Map<Role, Map<RatingContribution, Long>> sumsByRole = new EnumMap<>(Role.class);
    private final Map<Role, Integer> playerMatchesByRole = new EnumMap<>(Role.class);

    public RoleContributionCollector() {
        for (Role role : Role.values()) {
            sumsByRole.put(role, new EnumMap<>(RatingContribution.class));
            playerMatchesByRole.put(role, 0);
        }
    }

    @Override
    public void accept(RatingBreakdown breakdown) {
        Objects.requireNonNull(breakdown, "breakdown must not be null");
        Role role = breakdown.role();
        Map<RatingContribution, Long> sums = sumsByRole.get(role);
        for (RatingContribution contribution : RatingContribution.values()) {
            long tenths = breakdown.tenthsOf(contribution);
            sums.merge(contribution, tenths, Long::sum);
        }
        playerMatchesByRole.merge(role, 1, Integer::sum);
    }

    public List<RoleContributions> averages() {
        Role[] allRoles = Role.values();
        return Arrays.stream(allRoles)
                .map(this::averagesOf)
                .toList();
    }

    private RoleContributions averagesOf(Role role) {
        int playerMatches = playerMatchesByRole.get(role);
        Map<RatingContribution, Long> sums = sumsByRole.get(role);
        Map<RatingContribution, Double> averages = new EnumMap<>(RatingContribution.class);
        for (RatingContribution contribution : RatingContribution.values()) {
            long sum = sums.getOrDefault(contribution, NO_SUM);
            double average = averageOf(sum, playerMatches);
            averages.put(contribution, average);
        }
        return new RoleContributions(role, playerMatches, averages);
    }

    private double averageOf(long sum, int playerMatches) {
        if (playerMatches == 0) {
            return 0.0;
        }
        return (double) sum / playerMatches;
    }
}
