package org.tasktelemetry.matchsimulator.league.management;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.OptionalInt;

public record ExpectedPositions(Map<String, Integer> positionByTeam) {

    private static final Map<String, Integer> NO_POSITIONS = Collections.emptyMap();
    private static final ExpectedPositions NONE = new ExpectedPositions(NO_POSITIONS);

    public ExpectedPositions {
        Objects.requireNonNull(positionByTeam, "expected positions must not be null");
        requireValidEntries(positionByTeam);
        Map<String, Integer> copy = new LinkedHashMap<>(positionByTeam);
        positionByTeam = Collections.unmodifiableMap(copy);
    }

    public static ExpectedPositions none() {
        return NONE;
    }

    public OptionalInt positionOf(String teamName) {
        Integer position = positionByTeam.get(teamName);
        if (position == null) {
            return OptionalInt.empty();
        }
        return OptionalInt.of(position);
    }

    public boolean isEmpty() {
        return positionByTeam.isEmpty();
    }

    private static void requireValidEntries(Map<String, Integer> positionByTeam) {
        for (Map.Entry<String, Integer> entry : positionByTeam.entrySet()) {
            String teamName = entry.getKey();
            Integer position = entry.getValue();
            if (teamName == null || teamName.isBlank()) {
                throw new IllegalArgumentException("expected position team name must not be null or blank");
            }
            if (position == null || position < 1) {
                throw new IllegalArgumentException("expected position of " + teamName
                        + " must be at least 1, found " + position);
            }
        }
    }
}
