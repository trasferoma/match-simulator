package org.tasktelemetry.matchsimulator.calibration.fatigue;

import java.util.Objects;

import org.tasktelemetry.matchsimulator.engine.event.FatigueBand;
import org.tasktelemetry.matchsimulator.engine.team.Role;

public record PitchPlayerState(Role sector, int stamina, FatigueBand band) {

    public PitchPlayerState {
        Objects.requireNonNull(sector, "sector must not be null");
        Objects.requireNonNull(band, "band must not be null");
    }
}
