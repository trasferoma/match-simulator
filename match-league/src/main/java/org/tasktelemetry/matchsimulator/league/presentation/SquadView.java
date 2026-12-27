package org.tasktelemetry.matchsimulator.league.presentation;

import java.util.List;
import java.util.Objects;

public record SquadView(
        String teamName,
        String coachLine,
        String ambitionLabel,
        int maxStars,
        List<SquadGroupView> groups,
        List<String> placementLines) {

    private static final List<String> NO_PLACEMENTS = List.of();

    public SquadView {
        Objects.requireNonNull(teamName, "squad view team name must not be null");
        Objects.requireNonNull(coachLine, "squad view coach line must not be null");
        Objects.requireNonNull(ambitionLabel, "squad view ambition label must not be null");
        Objects.requireNonNull(groups, "squad view groups must not be null");
        Objects.requireNonNull(placementLines, "squad view placement lines must not be null");
        groups = List.copyOf(groups);
        placementLines = List.copyOf(placementLines);
        requireEveryPlayerWithinMaxStars(groups, maxStars);
    }

    public SquadView(String teamName, String coachLine, String ambitionLabel, int maxStars,
            List<SquadGroupView> groups) {
        this(teamName, coachLine, ambitionLabel, maxStars, groups, NO_PLACEMENTS);
    }

    public SquadView withPlacementLines(List<String> lines) {
        return new SquadView(teamName, coachLine, ambitionLabel, maxStars, groups, lines);
    }

    private static void requireEveryPlayerWithinMaxStars(List<SquadGroupView> groups, int maxStars) {
        for (SquadGroupView group : groups) {
            for (SquadPlayerView player : group.players()) {
                if (player.stars() > maxStars) {
                    String message = "stars of " + player.name() + " must not exceed " + maxStars + ", were "
                            + player.stars();
                    throw new IllegalArgumentException(message);
                }
            }
        }
    }
}
