package org.tasktelemetry.matchsimulator.summary.analysis;

import java.util.Objects;

import org.tasktelemetry.matchsimulator.engine.team.Role;

public final class OpposingSector {

    private OpposingSector() {
    }

    public static Role of(Role sector) {
        Objects.requireNonNull(sector, "sector must not be null");
        return switch (sector) {
            case DEFENDER -> Role.FORWARD;
            case MIDFIELDER -> Role.MIDFIELDER;
            case FORWARD -> Role.DEFENDER;
            case GOALKEEPER -> throw new IllegalArgumentException("the goalkeeper is not a sector of the analysis");
        };
    }
}
