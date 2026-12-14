package org.tasktelemetry.matchsimulator.league.economy;

record Score(String home, String away, int homeGoals, int awayGoals) {

    static Score of(String home, String away, int homeGoals, int awayGoals) {
        return new Score(home, away, homeGoals, awayGoals);
    }

    static Score homeWin(String home, String away) {
        return new Score(home, away, 1, 0);
    }

    static Score awayWin(String home, String away) {
        return new Score(home, away, 0, 1);
    }

    boolean isOf(String fixtureHome, String fixtureAway) {
        return home.equals(fixtureHome) && away.equals(fixtureAway);
    }
}
