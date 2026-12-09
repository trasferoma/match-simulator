package org.tasktelemetry.matchsimulator.league.simulation;

import java.util.List;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.coach.lineup.SideSelection;
import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.league.availability.MatchSquad;

public record FixtureSide(MatchSquad matchSquad, SideSelection selection) {

    public FixtureSide {
        Objects.requireNonNull(matchSquad, "fixture side match squad must not be null");
        Objects.requireNonNull(selection, "fixture side selection must not be null");
    }

    public Squad squad() {
        return matchSquad.squad();
    }

    public List<Player> youth() {
        return matchSquad.youth();
    }
}
