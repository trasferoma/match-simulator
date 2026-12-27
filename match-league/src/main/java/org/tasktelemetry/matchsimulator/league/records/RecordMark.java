package org.tasktelemetry.matchsimulator.league.records;

import java.util.Objects;

public record RecordMark(int value, RecordHolder holder, String runId) {

    private static final String SINGLE_EVENT = "";

    public RecordMark {
        Objects.requireNonNull(holder, "record holder must not be null");
        Objects.requireNonNull(runId, "run id must not be null");
    }

    public static RecordMark ofSingleEvent(int value, RecordHolder holder) {
        return new RecordMark(value, holder, SINGLE_EVENT);
    }

    public boolean continuesRunOf(RecordMark previous) {
        Objects.requireNonNull(previous, "previous mark must not be null");
        return !runId.equals(SINGLE_EVENT) && runId.equals(previous.runId);
    }
}
