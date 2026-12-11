package org.tasktelemetry.matchsimulator.league.history;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public final class SeasonHistory {

    private static final List<SeasonRecord> NO_RECORDS = List.of();
    private static final SeasonHistory EMPTY = new SeasonHistory(NO_RECORDS);

    private final List<SeasonRecord> records;

    private SeasonHistory(List<SeasonRecord> records) {
        this.records = records;
    }

    public static SeasonHistory empty() {
        return EMPTY;
    }

    public static SeasonHistory of(List<SeasonRecord> records) {
        Objects.requireNonNull(records, "history records must not be null");
        List<SeasonRecord> copy = new ArrayList<>();
        for (SeasonRecord record : records) {
            Objects.requireNonNull(record, "history records must not contain null");
            requireAfterTheLast(copy, record);
            copy.add(record);
        }
        List<SeasonRecord> immutableCopy = List.copyOf(copy);
        return new SeasonHistory(immutableCopy);
    }

    public SeasonHistory with(SeasonRecord record) {
        Objects.requireNonNull(record, "history record must not be null");
        requireAfterTheLast(records, record);
        List<SeasonRecord> extended = new ArrayList<>(records);
        extended.add(record);
        List<SeasonRecord> immutableExtended = List.copyOf(extended);
        return new SeasonHistory(immutableExtended);
    }

    public List<SeasonRecord> records() {
        return records;
    }

    public boolean isEmpty() {
        return records.isEmpty();
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof SeasonHistory history && records.equals(history.records);
    }

    @Override
    public int hashCode() {
        return records.hashCode();
    }

    @Override
    public String toString() {
        return "SeasonHistory" + records;
    }

    private static void requireAfterTheLast(List<SeasonRecord> existing, SeasonRecord record) {
        if (existing.isEmpty()) {
            return;
        }
        SeasonRecord last = existing.get(existing.size() - 1);
        int lastNumber = last.seasonNumber();
        if (record.seasonNumber() <= lastNumber) {
            throw new IllegalArgumentException("history season numbers must be strictly increasing: season "
                    + record.seasonNumber() + " does not follow season " + lastNumber);
        }
    }
}
