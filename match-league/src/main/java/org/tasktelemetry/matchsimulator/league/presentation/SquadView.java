package org.tasktelemetry.matchsimulator.league.presentation;

import java.util.List;
import java.util.Objects;

public record SquadView(
        String teamName,
        String coachLine,
        String ambitionLabel,
        int maxStars,
        List<SquadPlayerView> players) {

    public SquadView {
        Objects.requireNonNull(teamName, "squad view team name must not be null");
        Objects.requireNonNull(coachLine, "squad view coach line must not be null");
        Objects.requireNonNull(ambitionLabel, "squad view ambition label must not be null");
        Objects.requireNonNull(players, "squad view players must not be null");
        players = List.copyOf(players);
        requireEveryPlayerWithinMaxStars(players, maxStars);
    }

    private static void requireEveryPlayerWithinMaxStars(List<SquadPlayerView> players, int maxStars) {
        for (SquadPlayerView player : players) {
            if (player.stars() > maxStars) {
                String message = "stars of " + player.name() + " must not exceed " + maxStars + ", were "
                        + player.stars();
                throw new IllegalArgumentException(message);
            }
        }
    }
}
