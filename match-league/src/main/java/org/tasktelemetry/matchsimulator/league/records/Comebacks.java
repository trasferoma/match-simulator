package org.tasktelemetry.matchsimulator.league.records;

public record Comebacks(int made, int conceded) {

    private static final int NO_GOALS_RECOVERED = 0;

    public Comebacks {
        if (made < 0 || conceded < 0) {
            throw new IllegalArgumentException("comebacks must not be negative, were " + made + " and " + conceded);
        }
    }

    public static Comebacks none() {
        return new Comebacks(NO_GOALS_RECOVERED, NO_GOALS_RECOVERED);
    }
}
