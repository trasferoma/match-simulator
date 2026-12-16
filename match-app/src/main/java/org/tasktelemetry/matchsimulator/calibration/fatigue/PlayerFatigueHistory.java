package org.tasktelemetry.matchsimulator.calibration.fatigue;

import java.util.Objects;

import org.tasktelemetry.matchsimulator.engine.team.Role;

public record PlayerFatigueHistory(Role sector, int stamina, boolean wasTired, boolean wasExhausted) {

    public PlayerFatigueHistory {
        Objects.requireNonNull(sector, "sector must not be null");
    }
}
