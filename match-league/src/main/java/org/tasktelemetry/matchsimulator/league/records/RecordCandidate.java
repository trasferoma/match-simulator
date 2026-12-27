package org.tasktelemetry.matchsimulator.league.records;

import java.util.Objects;

public record RecordCandidate(RecordKey key, RecordMark mark) {

    public RecordCandidate {
        Objects.requireNonNull(key, "candidate key must not be null");
        Objects.requireNonNull(mark, "candidate mark must not be null");
    }
}
