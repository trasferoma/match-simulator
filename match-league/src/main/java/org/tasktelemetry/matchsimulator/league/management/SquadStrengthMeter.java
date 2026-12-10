package org.tasktelemetry.matchsimulator.league.management;

import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.stream.IntStream;

import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.PlayerAttributes;

public final class SquadStrengthMeter {

    public double strengthOf(Squad squad) {
        Objects.requireNonNull(squad, "squad must not be null");
        return squad.players().stream()
                .mapToDouble(this::strengthOfPlayer)
                .average()
                .orElseThrow();
    }

    public List<Squad> strongestFirst(List<Squad> squads) {
        Objects.requireNonNull(squads, "squads must not be null");
        Comparator<Squad> byStrength = Comparator.<Squad>comparingDouble(this::strengthOf).reversed();
        Comparator<Squad> byStrengthThenName = byStrength.thenComparing(Squad::name);
        return squads.stream()
                .sorted(byStrengthThenName)
                .toList();
    }

    private double strengthOfPlayer(Player player) {
        PlayerAttributes attributes = player.attributes();
        return IntStream.of(attributes.passing(), attributes.dribbling(), attributes.shooting(),
                        attributes.tackling(), attributes.positioning(), attributes.pace(), attributes.aerial(),
                        attributes.goalkeeping(), attributes.stamina())
                .average()
                .orElseThrow();
    }
}
