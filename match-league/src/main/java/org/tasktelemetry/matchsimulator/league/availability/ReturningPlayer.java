package org.tasktelemetry.matchsimulator.league.availability;

import java.util.Objects;

public record ReturningPlayer(String playerName, AbsenceCause cause) {

    public ReturningPlayer {
        Objects.requireNonNull(playerName, "returning player name must not be null");
        Objects.requireNonNull(cause, "returning player cause must not be null");
    }
}
