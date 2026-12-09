package org.tasktelemetry.matchsimulator.league.presentation;

import java.util.List;
import java.util.Objects;

public record SquadGroupView(String title, List<SquadPlayerView> players) {

    public SquadGroupView {
        Objects.requireNonNull(title, "squad group title must not be null");
        Objects.requireNonNull(players, "squad group players must not be null");
        players = List.copyOf(players);
    }
}
