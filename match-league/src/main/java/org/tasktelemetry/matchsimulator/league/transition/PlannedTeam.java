package org.tasktelemetry.matchsimulator.league.transition;

import java.util.Objects;

import org.tasktelemetry.matchsimulator.league.model.TeamTier;

public record PlannedTeam(String teamName, TeamTier tier) {

    public PlannedTeam {
        Objects.requireNonNull(teamName, "planned team name must not be null");
        Objects.requireNonNull(tier, "planned team tier must not be null");
        if (teamName.isBlank()) {
            throw new IllegalArgumentException("planned team name must not be blank");
        }
    }
}
