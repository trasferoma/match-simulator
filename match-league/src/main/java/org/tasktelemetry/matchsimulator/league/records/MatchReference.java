package org.tasktelemetry.matchsimulator.league.records;

import java.util.Objects;

import org.tasktelemetry.matchsimulator.league.simulation.MatchCompetition;

public record MatchReference(String opponent, int goalsFor, int goalsAgainst, MatchCompetition competition,
        boolean atHome) {

    public MatchReference {
        Objects.requireNonNull(opponent, "opponent must not be null");
        Objects.requireNonNull(competition, "competition must not be null");
        requireOpponentNotBlank(opponent);
        requireGoalsNotNegative(goalsFor, goalsAgainst);
    }

    private static void requireOpponentNotBlank(String opponent) {
        if (opponent.isBlank()) {
            throw new IllegalArgumentException("opponent must not be blank");
        }
    }

    private static void requireGoalsNotNegative(int goalsFor, int goalsAgainst) {
        if (goalsFor < 0 || goalsAgainst < 0) {
            throw new IllegalArgumentException("goals must not be negative, were " + goalsFor + " and "
                    + goalsAgainst);
        }
    }
}
