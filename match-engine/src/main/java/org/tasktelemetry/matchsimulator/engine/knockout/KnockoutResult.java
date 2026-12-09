package org.tasktelemetry.matchsimulator.engine.knockout;

import java.util.Objects;

import org.tasktelemetry.matchsimulator.engine.MatchSide;

public record KnockoutResult(MatchSide winner, int homeGoals, int awayGoals, KnockoutStage decidedIn,
        int homeShootoutGoals, int awayShootoutGoals) {

    public KnockoutResult {
        Objects.requireNonNull(winner, "winner must not be null");
        Objects.requireNonNull(decidedIn, "decision stage must not be null");
        requireNotNegative("home goals", homeGoals);
        requireNotNegative("away goals", awayGoals);
        requireNotNegative("home shootout goals", homeShootoutGoals);
        requireNotNegative("away shootout goals", awayShootoutGoals);
        if (decidedIn == KnockoutStage.SHOOTOUT) {
            requireWinnerLeadsTheShootout(winner, homeGoals, awayGoals, homeShootoutGoals, awayShootoutGoals);
        } else {
            requireWinnerLeadsTheGoals(winner, homeGoals, awayGoals, homeShootoutGoals, awayShootoutGoals);
        }
    }

    public int goalsOf(MatchSide side) {
        return switch (side) {
            case HOME -> homeGoals;
            case AWAY -> awayGoals;
        };
    }

    public int shootoutGoalsOf(MatchSide side) {
        return switch (side) {
            case HOME -> homeShootoutGoals;
            case AWAY -> awayShootoutGoals;
        };
    }

    public boolean hasShootout() {
        return decidedIn == KnockoutStage.SHOOTOUT;
    }

    private static void requireWinnerLeadsTheShootout(MatchSide winner, int homeGoals, int awayGoals,
            int homeShootoutGoals, int awayShootoutGoals) {
        if (homeGoals != awayGoals) {
            throw new IllegalArgumentException("a result decided by a shootout needs level goals, were " + homeGoals
                    + " and " + awayGoals);
        }
        int winnerShootoutGoals = valueOfSide(winner, homeShootoutGoals, awayShootoutGoals);
        MatchSide loser = winner.opposite();
        int loserShootoutGoals = valueOfSide(loser, homeShootoutGoals, awayShootoutGoals);
        if (winnerShootoutGoals <= loserShootoutGoals) {
            throw new IllegalArgumentException("the winner must score more in the shootout, but the shootout goals"
                    + " were " + homeShootoutGoals + " and " + awayShootoutGoals + " for winner " + winner);
        }
    }

    private static void requireWinnerLeadsTheGoals(MatchSide winner, int homeGoals, int awayGoals,
            int homeShootoutGoals, int awayShootoutGoals) {
        if (homeShootoutGoals != 0 || awayShootoutGoals != 0) {
            throw new IllegalArgumentException("a result decided without a shootout has no shootout goals, were "
                    + homeShootoutGoals + " and " + awayShootoutGoals);
        }
        int winnerGoals = valueOfSide(winner, homeGoals, awayGoals);
        MatchSide loser = winner.opposite();
        int loserGoals = valueOfSide(loser, homeGoals, awayGoals);
        if (winnerGoals <= loserGoals) {
            throw new IllegalArgumentException("the winner must score more goals, but the goals were " + homeGoals
                    + " and " + awayGoals + " for winner " + winner);
        }
    }

    private static int valueOfSide(MatchSide side, int homeValue, int awayValue) {
        return switch (side) {
            case HOME -> homeValue;
            case AWAY -> awayValue;
        };
    }

    private static void requireNotNegative(String name, int value) {
        if (value < 0) {
            throw new IllegalArgumentException(name + " must not be negative, was " + value);
        }
    }
}
