package org.tasktelemetry.matchsimulator.league.records;

import java.util.Collections;
import java.util.Map;
import java.util.Objects;
import java.util.SortedMap;
import java.util.TreeMap;

public record CareerTotals(SortedMap<RecordKey, Integer> values) {

    private static final int NOTHING_COUNTED = 0;

    public CareerTotals {
        Objects.requireNonNull(values, "career totals must not be null");
        SortedMap<RecordKey, Integer> copy = new TreeMap<>();
        copy.putAll(values);
        copy.values().forEach(Objects::requireNonNull);
        values = Collections.unmodifiableSortedMap(copy);
    }

    public static CareerTotals none() {
        SortedMap<RecordKey, Integer> nothing = new TreeMap<>();
        return new CareerTotals(nothing);
    }

    public int valueOf(RecordKey key) {
        Objects.requireNonNull(key, "record key must not be null");
        return values.getOrDefault(key, NOTHING_COUNTED);
    }

    public CareerTotals plus(Map<RecordKey, Integer> additions) {
        Objects.requireNonNull(additions, "career total additions must not be null");
        SortedMap<RecordKey, Integer> sums = new TreeMap<>(values);
        additions.forEach((key, amount) -> sums.merge(key, amount, Integer::sum));
        return new CareerTotals(sums);
    }
}
