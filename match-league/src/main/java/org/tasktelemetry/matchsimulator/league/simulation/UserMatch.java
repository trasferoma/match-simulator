package org.tasktelemetry.matchsimulator.league.simulation;

import java.util.Objects;

import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.state.Score;
import org.tasktelemetry.matchsimulator.league.model.ExternalMatchResult;

public record UserMatch(int round, Squad home, Squad away, long seed, MatchSide userSide) {

    public UserMatch {
        Objects.requireNonNull(home, "user match home must not be null");
        Objects.requireNonNull(away, "user match away must not be null");
        Objects.requireNonNull(userSide, "user match user side must not be null");
        requireRoundFromOne(round);
    }

    public ExternalMatchResult resultWith(Score officialScore) {
        Objects.requireNonNull(officialScore, "official score must not be null");
        return new ExternalMatchResult(home.name(), away.name(), officialScore.home(), officialScore.away());
    }

    private static void requireRoundFromOne(int round) {
        if (round < 1) {
            throw new IllegalArgumentException("round must be at least 1, was " + round);
        }
    }
}
