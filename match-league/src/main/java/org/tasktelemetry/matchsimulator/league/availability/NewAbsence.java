package org.tasktelemetry.matchsimulator.league.availability;

import java.util.Objects;

public record NewAbsence(String playerName, AbsenceCause cause, int roundsMissed) {

    public NewAbsence {
        Objects.requireNonNull(playerName, "new absence player name must not be null");
        Objects.requireNonNull(cause, "new absence cause must not be null");
        if (roundsMissed < 1) {
            throw new IllegalArgumentException("a new absence misses at least one round, was " + roundsMissed);
        }
    }
}
