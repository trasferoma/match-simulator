package org.tasktelemetry.matchsimulator.league.leaders;

import java.util.List;
import java.util.Objects;
import java.util.function.ToIntFunction;

public record GroupPodium(String division, int index, List<ScorerRow> scorers, List<GoalkeeperRow> goalkeepers) {

    public static final int MAX_PLACES = LeadersProfile.DEFAULT_PODIUM_SIZE;

    public GroupPodium {
        Objects.requireNonNull(division, "podium division must not be null");
        Objects.requireNonNull(scorers, "podium scorers must not be null");
        Objects.requireNonNull(goalkeepers, "podium goalkeepers must not be null");
        requireNotBlankDivision(division);
        requireNotNegativeIndex(index);
        scorers = List.copyOf(scorers);
        goalkeepers = List.copyOf(goalkeepers);
        requirePlacesWithinLimit("scorers", scorers.size());
        requirePlacesWithinLimit("goalkeepers", goalkeepers.size());
        requireConsecutivePositions("scorers", scorers, ScorerRow::position);
        requireConsecutivePositions("goalkeepers", goalkeepers, GoalkeeperRow::position);
    }

    private static void requireNotBlankDivision(String division) {
        if (division.isBlank()) {
            throw new IllegalArgumentException("podium division must not be blank");
        }
    }

    private static void requireNotNegativeIndex(int index) {
        if (index < 0) {
            throw new IllegalArgumentException("podium group index must not be negative, was " + index);
        }
    }

    private static void requirePlacesWithinLimit(String ranking, int places) {
        if (places > MAX_PLACES) {
            throw new IllegalArgumentException(
                    "podium " + ranking + " must have at most " + MAX_PLACES + " places, had " + places);
        }
    }

    private static <T> void requireConsecutivePositions(String ranking, List<T> rows, ToIntFunction<T> position) {
        for (int slot = 0; slot < rows.size(); slot++) {
            int expected = slot + 1;
            T row = rows.get(slot);
            int actual = position.applyAsInt(row);
            if (actual != expected) {
                throw new IllegalArgumentException("podium " + ranking + " positions must be consecutive from 1, "
                        + "expected " + expected + " but was " + actual);
            }
        }
    }
}
