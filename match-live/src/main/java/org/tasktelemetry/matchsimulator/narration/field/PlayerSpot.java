package org.tasktelemetry.matchsimulator.narration.field;

import java.util.Objects;

public record PlayerSpot(FieldPlayer player, PitchPoint position) {

    public PlayerSpot {
        Objects.requireNonNull(player, "spot player must not be null");
        Objects.requireNonNull(position, "spot position must not be null");
    }
}
