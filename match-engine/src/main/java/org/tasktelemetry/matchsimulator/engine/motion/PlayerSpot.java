package org.tasktelemetry.matchsimulator.engine.motion;

import java.util.Objects;

import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.team.Player;

public record PlayerSpot(Player player, MatchSide side, double x, double y) {

    public PlayerSpot {
        Objects.requireNonNull(player, "spot player must not be null");
        Objects.requireNonNull(side, "spot side must not be null");
    }
}
