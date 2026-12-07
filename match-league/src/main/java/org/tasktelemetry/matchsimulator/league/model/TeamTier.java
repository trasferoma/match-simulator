package org.tasktelemetry.matchsimulator.league.model;

public enum TeamTier {
    STRONG(Ambition.TITLE),
    MEDIUM(Ambition.BEST_POSITION),
    WEAK(Ambition.SURVIVAL);

    private final Ambition ambition;

    TeamTier(Ambition ambition) {
        this.ambition = ambition;
    }

    public Ambition ambition() {
        return ambition;
    }
}
