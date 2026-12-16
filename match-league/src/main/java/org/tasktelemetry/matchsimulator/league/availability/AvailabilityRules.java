package org.tasktelemetry.matchsimulator.league.availability;

import java.util.List;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;
import org.tasktelemetry.matchsimulator.league.model.PlayerId;

public final class AvailabilityRules {

    public List<Player> unavailableOf(LeagueTeam team, Absences absences, int round) {
        Objects.requireNonNull(team, "team must not be null");
        Objects.requireNonNull(absences, "absences must not be null");
        return team.squad().players().stream()
                .filter(player -> isAbsentAt(team, player, absences, round))
                .toList();
    }

    private boolean isAbsentAt(LeagueTeam team, Player player, Absences absences, int round) {
        PlayerId id = team.idOf(player.name());
        return absences.isAbsentAt(id, round);
    }
}
