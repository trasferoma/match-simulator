package org.tasktelemetry.matchsimulator.league.records;

import java.util.List;
import java.util.Objects;

public record RecordBookUpdate(RecordBook book, List<BrokenRecord> broken) {

    public RecordBookUpdate {
        Objects.requireNonNull(book, "record book must not be null");
        Objects.requireNonNull(broken, "broken records must not be null");
        broken = List.copyOf(broken);
    }
}
