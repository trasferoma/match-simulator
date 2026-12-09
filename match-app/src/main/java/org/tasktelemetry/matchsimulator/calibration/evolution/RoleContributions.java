package org.tasktelemetry.matchsimulator.calibration.evolution;

import java.util.Map;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.summary.RatingContribution;

public record RoleContributions(Role role, int playerMatches, Map<RatingContribution, Double> averageTenths) {

    public RoleContributions {
        Objects.requireNonNull(role, "role must not be null");
        Objects.requireNonNull(averageTenths, "average contributions must not be null");
        averageTenths = Map.copyOf(averageTenths);
    }
}
