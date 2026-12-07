package org.tasktelemetry.matchsimulator.league.model;

import java.util.Objects;

public record MatchResult(int round, String home, String away, int homeGoals, int awayGoals) {

    public MatchResult {
        Objects.requireNonNull(home, "result home must not be null");
        Objects.requireNonNull(away, "result away must not be null");
        requireRoundFromOne(round);
        requireNotNegative("home goals", homeGoals);
        requireNotNegative("away goals", awayGoals);
    }

    private static void requireRoundFromOne(int round) {
        if (round < 1) {
            throw new IllegalArgumentException("result round starts from 1, was " + round);
        }
    }

    private static void requireNotNegative(String field, int goals) {
        if (goals < 0) {
            throw new IllegalArgumentException("result " + field + " must not be negative, was " + goals);
        }
    }
}
