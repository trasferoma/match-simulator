package org.tasktelemetry.matchsimulator.calibration.evolution;

import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.league.rating.SeasonPerformance;

public final class RoleRatingCollector {

    private final Map<Role, RoleRatingAccumulator> accumulators = new EnumMap<>(Role.class);

    public RoleRatingCollector(RatingsBenchConfig config) {
        Objects.requireNonNull(config, "config must not be null");
        RatingTargets targets = config.targets();
        int minimumMinutes = config.minimumMinutesForCorrelation();
        for (Role role : Role.values()) {
            RoleRatingAccumulator accumulator = new RoleRatingAccumulator(role, targets, minimumMinutes);
            accumulators.put(role, accumulator);
        }
    }

    public void addVote(Role role, int ratingTenths) {
        RoleRatingAccumulator accumulator = accumulatorOf(role);
        accumulator.addVote(ratingTenths);
    }

    public void addPlayerWithoutVote(Role role) {
        RoleRatingAccumulator accumulator = accumulatorOf(role);
        accumulator.addPlayerWithoutVote();
    }

    public void addPlayerWithVote(Role role, double level, SeasonPerformance performance) {
        Objects.requireNonNull(performance, "performance must not be null");
        RoleRatingAccumulator accumulator = accumulatorOf(role);
        int minutes = performance.minutes();
        int averageTenths = performance.averageTenths();
        accumulator.addPlayerWithVote(level, minutes, averageTenths);
    }

    public List<RoleRatingStatistics> statistics() {
        Role[] allRoles = Role.values();
        return Arrays.stream(allRoles)
                .map(this::accumulatorOf)
                .map(RoleRatingAccumulator::statistics)
                .toList();
    }

    private RoleRatingAccumulator accumulatorOf(Role role) {
        Objects.requireNonNull(role, "role must not be null");
        return accumulators.get(role);
    }
}
