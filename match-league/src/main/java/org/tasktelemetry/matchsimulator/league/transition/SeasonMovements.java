package org.tasktelemetry.matchsimulator.league.transition;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

public record SeasonMovements(List<TeamMovement> movements) {

    public SeasonMovements {
        Objects.requireNonNull(movements, "season movements must not be null");
        movements = List.copyOf(movements);
        requireEachTeamMovesOnce(movements);
    }

    public Optional<TeamMovement> movementOf(String team) {
        Objects.requireNonNull(team, "team must not be null");
        return movements.stream()
                .filter(movement -> movement.teamName().equals(team))
                .findFirst();
    }

    private static void requireEachTeamMovesOnce(List<TeamMovement> movements) {
        Set<String> seen = new LinkedHashSet<>();
        for (TeamMovement movement : movements) {
            if (!seen.add(movement.teamName())) {
                throw new IllegalArgumentException(
                        "a team has one movement per season, repeated: " + movement.teamName());
            }
        }
    }
}
