package org.tasktelemetry.matchsimulator.league.generation;

import java.util.List;
import java.util.Objects;

public record SquadSpecification(
        String squadName,
        String coachName,
        int coachTacticalReading,
        List<String> playerNames,
        int strength) {

    public SquadSpecification {
        Objects.requireNonNull(playerNames, "player names must not be null");
        playerNames = List.copyOf(playerNames);
        requireOneNamePerRosterPlace(playerNames);
        requireDistinctNames(playerNames);
    }

    private static void requireOneNamePerRosterPlace(List<String> playerNames) {
        if (playerNames.size() != SquadGenerator.ROSTER_SIZE) {
            throw new IllegalArgumentException("a squad needs " + SquadGenerator.ROSTER_SIZE
                    + " player names, got " + playerNames.size());
        }
    }

    private static void requireDistinctNames(List<String> playerNames) {
        long distinctNames = playerNames.stream()
                .distinct()
                .count();
        if (distinctNames != playerNames.size()) {
            throw new IllegalArgumentException("player names of a squad must be distinct");
        }
    }
}
