package org.tasktelemetry.matchsimulator.league.simulation;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.engine.team.Player;

public record FixtureSides(FixtureSide home, FixtureSide away) {

    public FixtureSides {
        Objects.requireNonNull(home, "fixture home side must not be null");
        Objects.requireNonNull(away, "fixture away side must not be null");
    }

    public List<Player> youth() {
        List<Player> youth = new ArrayList<>(home.youth());
        youth.addAll(away.youth());
        return List.copyOf(youth);
    }
}
