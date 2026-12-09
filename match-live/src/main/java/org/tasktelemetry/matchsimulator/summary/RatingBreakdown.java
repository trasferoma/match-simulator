package org.tasktelemetry.matchsimulator.summary;

import java.util.Map;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.engine.team.Role;

public record RatingBreakdown(Role role, Map<RatingContribution, Integer> tenthsByContribution) {

    private static final int NO_CONTRIBUTION = 0;

    public RatingBreakdown {
        Objects.requireNonNull(role, "breakdown role must not be null");
        Objects.requireNonNull(tenthsByContribution, "breakdown contributions must not be null");
        tenthsByContribution = Map.copyOf(tenthsByContribution);
    }

    public int tenthsOf(RatingContribution contribution) {
        return tenthsByContribution.getOrDefault(contribution, NO_CONTRIBUTION);
    }
}
