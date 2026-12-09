package org.tasktelemetry.matchsimulator.league.model;

import java.util.Objects;

public record CupTie(String home, String away, int homeGoals, int awayGoals, int homeShootoutGoals,
        int awayShootoutGoals, String winner, CupDecision decision) {

    public CupTie {
        Objects.requireNonNull(home, "cup tie home must not be null");
        Objects.requireNonNull(away, "cup tie away must not be null");
        Objects.requireNonNull(winner, "cup tie winner must not be null");
        Objects.requireNonNull(decision, "cup tie decision must not be null");
        requireNameNotBlank("home", home);
        requireNameNotBlank("away", away);
        requireDifferentTeams(home, away);
        requireNotNegative("home goals", homeGoals);
        requireNotNegative("away goals", awayGoals);
        requireNotNegative("home shootout goals", homeShootoutGoals);
        requireNotNegative("away shootout goals", awayShootoutGoals);
        requireWinnerAmongTheTeams(home, away, winner);
        requireShootoutGoalsOnlyWithPenalties(decision, homeShootoutGoals, awayShootoutGoals);
        if (decision == CupDecision.PENALTIES) {
            requireLevelAfterPlay(homeGoals, awayGoals);
            requireWinnerLeads("shootout goals", home, away, homeShootoutGoals, awayShootoutGoals, winner);
        } else {
            requireWinnerLeads("goals", home, away, homeGoals, awayGoals, winner);
        }
    }

    public String loser() {
        return winner.equals(home) ? away : home;
    }

    private static void requireShootoutGoalsOnlyWithPenalties(CupDecision decision, int homeShootoutGoals,
            int awayShootoutGoals) {
        boolean hasShootoutGoals = homeShootoutGoals != 0 || awayShootoutGoals != 0;
        if (decision != CupDecision.PENALTIES && hasShootoutGoals) {
            throw new IllegalArgumentException("a cup tie decided in " + decision
                    + " has no shootout goals, found " + homeShootoutGoals + "-" + awayShootoutGoals);
        }
    }

    private static void requireLevelAfterPlay(int homeGoals, int awayGoals) {
        if (homeGoals != awayGoals) {
            throw new IllegalArgumentException("a cup tie decided by penalties is level after play, found "
                    + homeGoals + "-" + awayGoals);
        }
    }

    private static void requireWinnerLeads(String what, String home, String away, int homeValue, int awayValue,
            String winner) {
        if (homeValue == awayValue) {
            throw new IllegalArgumentException("the " + what + " of a decided cup tie must differ, found "
                    + homeValue + "-" + awayValue);
        }
        String leader = homeValue > awayValue ? home : away;
        if (!winner.equals(leader)) {
            throw new IllegalArgumentException("the winner of a cup tie must be the team with more " + what
                    + ", " + leader + ", found " + winner);
        }
    }

    private static void requireNameNotBlank(String side, String name) {
        if (name.isBlank()) {
            throw new IllegalArgumentException("cup tie " + side + " must not be blank");
        }
    }

    private static void requireDifferentTeams(String home, String away) {
        if (home.equals(away)) {
            throw new IllegalArgumentException("a cup tie needs two different teams, found " + home + " twice");
        }
    }

    private static void requireNotNegative(String what, int value) {
        if (value < 0) {
            throw new IllegalArgumentException("cup tie " + what + " must not be negative, found " + value);
        }
    }

    private static void requireWinnerAmongTheTeams(String home, String away, String winner) {
        if (!winner.equals(home) && !winner.equals(away)) {
            throw new IllegalArgumentException(
                    "the winner of a cup tie must be " + home + " or " + away + ", found " + winner);
        }
    }
}
