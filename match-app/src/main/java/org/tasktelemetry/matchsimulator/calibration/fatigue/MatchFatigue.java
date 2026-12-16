package org.tasktelemetry.matchsimulator.calibration.fatigue;

import java.util.List;
import java.util.Objects;

public record MatchFatigue(TeamFatigue home, TeamFatigue away) {

    public MatchFatigue {
        Objects.requireNonNull(home, "home fatigue must not be null");
        Objects.requireNonNull(away, "away fatigue must not be null");
    }

    public List<TeamFatigue> teams() {
        return List.of(home, away);
    }

    public boolean hasExhaustedPlayers() {
        return home.hasExhaustedPlayers() || away.hasExhaustedPlayers();
    }
}
