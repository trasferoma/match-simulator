package org.tasktelemetry.matchsimulator.league.presentation;

import java.util.Objects;

public record LeaderLineView(String positionText, String playerName, String teamName, String figureText,
        boolean ofUserTeam) {

    public LeaderLineView {
        Objects.requireNonNull(positionText, "leader line position text must not be null");
        Objects.requireNonNull(playerName, "leader line player name must not be null");
        Objects.requireNonNull(teamName, "leader line team name must not be null");
        Objects.requireNonNull(figureText, "leader line figure text must not be null");
    }
}
