package org.tasktelemetry.matchsimulator.engine.team;

public enum PlayStyle {
    BALANCED,
    ATTACKING,
    DEFENSIVE,
    POSSESSION,
    COUNTER_ATTACK,
    PRECAUTION;

    public boolean isSituational() {
        return this == PRECAUTION;
    }
}
