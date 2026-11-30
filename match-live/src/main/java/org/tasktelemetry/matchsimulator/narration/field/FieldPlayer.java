package org.tasktelemetry.matchsimulator.narration.field;

import java.util.Objects;

import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.team.Player;

public record FieldPlayer(Player player, MatchSide side) {

    public FieldPlayer {
        Objects.requireNonNull(player, "field player must not be null");
        Objects.requireNonNull(side, "field player side must not be null");
    }
}
