package org.tasktelemetry.matchsimulator.league.standings;

import java.util.Objects;

import org.tasktelemetry.matchsimulator.league.model.TeamTier;

public record StandingsRow(int position, String teamName, TeamTier tier, int played, int wins, int draws, int losses,
        int goalsFor, int goalsAgainst, int points) {

    public StandingsRow {
        Objects.requireNonNull(teamName, "standings team name must not be null");
        Objects.requireNonNull(tier, "standings team tier must not be null");
        requirePositionFromOne(position);
        requireNotNegative("played", played);
        requireNotNegative("wins", wins);
        requireNotNegative("draws", draws);
        requireNotNegative("losses", losses);
        requireNotNegative("goalsFor", goalsFor);
        requireNotNegative("goalsAgainst", goalsAgainst);
        requireNotNegative("points", points);
    }

    public int goalDifference() {
        return goalsFor - goalsAgainst;
    }

    StandingsRow withPosition(int newPosition) {
        return new StandingsRow(newPosition, teamName, tier, played, wins, draws, losses, goalsFor, goalsAgainst,
                points);
    }

    private static void requirePositionFromOne(int position) {
        if (position < 1) {
            throw new IllegalArgumentException("standings position starts from 1, was " + position);
        }
    }

    private static void requireNotNegative(String field, int value) {
        if (value < 0) {
            throw new IllegalArgumentException("standings " + field + " must not be negative, was " + value);
        }
    }
}
