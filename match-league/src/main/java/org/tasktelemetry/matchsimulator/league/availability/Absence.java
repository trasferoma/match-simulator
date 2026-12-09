package org.tasktelemetry.matchsimulator.league.availability;

import java.util.Objects;

public record Absence(AbsenceCause cause, int returnRound) {

    public Absence {
        Objects.requireNonNull(cause, "absence cause must not be null");
    }

    public int roundsLeftAt(int round) {
        return returnRound - round;
    }

    public boolean isAbsentAt(int round) {
        return roundsLeftAt(round) > 0;
    }
}
