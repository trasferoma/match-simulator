package org.tasktelemetry.matchsimulator.league.economy;

import java.util.Collection;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

final class ProfileValueUtility {

    private ProfileValueUtility() {
    }

    static void requirePositive(String name, int value) {
        if (value <= 0) {
            throw new IllegalArgumentException(name + " must be positive, found " + value);
        }
    }

    static void requirePositive(String name, double value) {
        boolean usable = value > 0 && Double.isFinite(value);
        if (!usable) {
            throw new IllegalArgumentException(name + " must be positive, found " + value);
        }
    }

    static void requireNotNegative(String name, int value) {
        if (value < 0) {
            throw new IllegalArgumentException(name + " must not be negative, found " + value);
        }
    }

    static void requireNotNegative(String name, double value) {
        boolean usable = value >= 0 && Double.isFinite(value);
        if (!usable) {
            throw new IllegalArgumentException(name + " must not be negative, found " + value);
        }
    }

    static void requireAtMost(String name, int value, int limit) {
        if (value > limit) {
            throw new IllegalArgumentException(name + " must be at most " + limit + ", found " + value);
        }
    }

    static void requireNotEmpty(String name, Collection<?> values) {
        if (values.isEmpty()) {
            throw new IllegalArgumentException(name + " must not be empty");
        }
    }

    static void requireAllPositive(String name, Collection<Integer> values) {
        for (int value : values) {
            requirePositive(name, value);
        }
    }

    static List<Integer> positiveListCopy(String name, List<Integer> values) {
        requireNotEmpty(name, values);
        requireAllPositive(name, values);
        return List.copyOf(values);
    }

    static <K extends Enum<K>> void requireEveryKey(String name, Class<K> keyType, Map<K, ?> values) {
        for (K key : keyType.getEnumConstants()) {
            if (!values.containsKey(key)) {
                throw new IllegalArgumentException(name + " must have a value for " + key);
            }
        }
    }

    static <K extends Enum<K>, V> Map<K, V> unmodifiableCopy(Class<K> keyType, Map<K, V> values) {
        Map<K, V> copy = new EnumMap<>(keyType);
        copy.putAll(values);
        return Collections.unmodifiableMap(copy);
    }

    static <T> T valueOfSeries(List<T> valueBySeriesRank, int seriesRank) {
        requirePositive("series rank", seriesRank);
        int lastRank = valueBySeriesRank.size();
        int index = Math.min(seriesRank, lastRank) - 1;
        return valueBySeriesRank.get(index);
    }
}
