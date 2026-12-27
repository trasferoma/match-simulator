package org.tasktelemetry.matchsimulator.league.records;

import java.util.Objects;

public record SeasonCounters(int cleanSheets, int failedToScore, int yellowCards, int redCards, int injuries) {

    public SeasonCounters {
        if (cleanSheets < 0 || failedToScore < 0 || yellowCards < 0 || redCards < 0 || injuries < 0) {
            throw new IllegalArgumentException("season counters must not be negative, were " + cleanSheets + ", "
                    + failedToScore + ", " + yellowCards + ", " + redCards + " and " + injuries);
        }
    }

    public static SeasonCounters none() {
        return new SeasonCounters(0, 0, 0, 0, 0);
    }

    public SeasonCounters plus(SeasonCounters other) {
        Objects.requireNonNull(other, "season counters to add must not be null");
        return new SeasonCounters(cleanSheets + other.cleanSheets, failedToScore + other.failedToScore,
                yellowCards + other.yellowCards, redCards + other.redCards, injuries + other.injuries);
    }
}
