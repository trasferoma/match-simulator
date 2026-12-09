package org.tasktelemetry.matchsimulator.league.availability;

import java.util.List;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.engine.team.Player;

public final class AvailabilityRules {

    public List<Player> unavailableOf(Squad squad, Absences absences, int round) {
        Objects.requireNonNull(squad, "squad must not be null");
        Objects.requireNonNull(absences, "absences must not be null");
        return squad.players().stream()
                .filter(player -> absences.isAbsentAt(squad.name(), player.name(), round))
                .toList();
    }
}
