package org.tasktelemetry.matchsimulator.league.availability;

import java.util.List;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.engine.team.Player;

public record MatchSquad(Squad squad, List<Player> unavailable, List<Player> youth) {

    public MatchSquad {
        Objects.requireNonNull(squad, "match squad must not be null");
        Objects.requireNonNull(unavailable, "unavailable players must not be null");
        Objects.requireNonNull(youth, "youth players must not be null");
        unavailable = List.copyOf(unavailable);
        youth = List.copyOf(youth);
    }

    public static MatchSquad of(Squad squad) {
        List<Player> noPlayers = List.of();
        return new MatchSquad(squad, noPlayers, noPlayers);
    }
}
