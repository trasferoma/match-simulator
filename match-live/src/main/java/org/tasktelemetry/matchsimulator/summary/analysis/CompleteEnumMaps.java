package org.tasktelemetry.matchsimulator.summary.analysis;

import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

final class CompleteEnumMaps {

    private CompleteEnumMaps() {
    }

    static <K extends Enum<K>, V> Map<K, V> everyKey(String name, Class<K> type, Map<K, V> values) {
        Set<K> allKeys = EnumSet.allOf(type);
        return exactKeys(name, type, allKeys, values);
    }

    static <K extends Enum<K>, V> Map<K, V> exactKeys(String name, Class<K> type, Set<K> requiredKeys,
            Map<K, V> values) {
        Objects.requireNonNull(values, name + " must not be null");
        Map<K, V> copy = new EnumMap<>(type);
        copy.putAll(values);
        if (copy.containsValue(null)) {
            throw new NullPointerException(name + " must not contain null values");
        }
        if (!copy.keySet().equals(requiredKeys)) {
            throw new IllegalArgumentException(name + " must have exactly the keys " + requiredKeys + ", had "
                    + copy.keySet());
        }
        return Collections.unmodifiableMap(copy);
    }
}
