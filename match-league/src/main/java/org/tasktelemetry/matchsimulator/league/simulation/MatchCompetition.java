package org.tasktelemetry.matchsimulator.league.simulation;

import org.tasktelemetry.matchsimulator.engine.MatchFormat;

public enum MatchCompetition {
    LEAGUE(MatchFormat.REGULAR),
    CUP(MatchFormat.KNOCKOUT);

    private final MatchFormat format;

    MatchCompetition(MatchFormat format) {
        this.format = format;
    }

    public MatchFormat format() {
        return format;
    }
}
