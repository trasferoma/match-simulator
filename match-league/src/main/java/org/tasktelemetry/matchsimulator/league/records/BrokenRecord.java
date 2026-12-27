package org.tasktelemetry.matchsimulator.league.records;

import java.util.Objects;

public record BrokenRecord(RecordKey key, RecordMark previous, RecordMark current) {

    public BrokenRecord {
        Objects.requireNonNull(key, "broken record key must not be null");
        Objects.requireNonNull(previous, "previous mark must not be null");
        Objects.requireNonNull(current, "current mark must not be null");
    }
}
