package org.tasktelemetry.matchsimulator.league.market.computer;

import java.util.Objects;

import org.tasktelemetry.matchsimulator.league.model.PlayerId;

public record ComputerMove(String team, Kind kind, PlayerId player) {

    public enum Kind {
        BUY_TO_MINIMUM,
        BUY_REINFORCEMENT,
        BUY_BARGAIN,
        LIST_FOR_SALE
    }

    public ComputerMove {
        Objects.requireNonNull(team, "move team must not be null");
        Objects.requireNonNull(kind, "move kind must not be null");
        Objects.requireNonNull(player, "move player must not be null");
    }

    public boolean isPurchase() {
        return kind != Kind.LIST_FOR_SALE;
    }
}
