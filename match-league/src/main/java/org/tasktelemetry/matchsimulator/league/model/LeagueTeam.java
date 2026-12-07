package org.tasktelemetry.matchsimulator.league.model;

import java.util.Objects;

import org.tasktelemetry.matchsimulator.coach.squad.Squad;

public record LeagueTeam(Squad squad, TeamTier tier) {

    public LeagueTeam {
        Objects.requireNonNull(squad, "league team squad must not be null");
        Objects.requireNonNull(tier, "league team tier must not be null");
    }

    public String name() {
        return squad.name();
    }
}
