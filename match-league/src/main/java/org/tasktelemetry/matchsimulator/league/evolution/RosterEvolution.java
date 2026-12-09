package org.tasktelemetry.matchsimulator.league.evolution;

import java.util.List;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.engine.team.Player;

public record RosterEvolution(String teamName, Squad squad, List<PlayerEvolution> evolved, List<Player> retired,
        List<Player> arrived) {

    public RosterEvolution {
        Objects.requireNonNull(teamName, "roster evolution team name must not be null");
        Objects.requireNonNull(squad, "roster evolution squad must not be null");
        Objects.requireNonNull(evolved, "roster evolution evolved players must not be null");
        Objects.requireNonNull(retired, "roster evolution retired players must not be null");
        Objects.requireNonNull(arrived, "roster evolution arrived players must not be null");
        evolved = List.copyOf(evolved);
        retired = List.copyOf(retired);
        arrived = List.copyOf(arrived);
    }
}
