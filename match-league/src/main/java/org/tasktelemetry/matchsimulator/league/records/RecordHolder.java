package org.tasktelemetry.matchsimulator.league.records;

import java.util.Objects;
import java.util.Optional;

public record RecordHolder(String teamName, String playerName, int seasonNumber, MatchReference matchReference) {

    private static final String NO_PLAYER = "";
    private static final MatchReference NO_MATCH = null;
    private static final int FIRST_SEASON = 1;

    public RecordHolder {
        Objects.requireNonNull(teamName, "team name must not be null");
        Objects.requireNonNull(playerName, "player name must not be null");
        requireTeamNameNotBlank(teamName);
        requireSeasonFromOne(seasonNumber);
    }

    public static RecordHolder of(String teamName, int seasonNumber) {
        return new RecordHolder(teamName, NO_PLAYER, seasonNumber, NO_MATCH);
    }

    public static RecordHolder ofMatch(String teamName, int seasonNumber, MatchReference matchReference) {
        Objects.requireNonNull(matchReference, "match reference must not be null");
        return new RecordHolder(teamName, NO_PLAYER, seasonNumber, matchReference);
    }

    public static RecordHolder ofTransfer(String teamName, String playerName, int seasonNumber) {
        return new RecordHolder(teamName, playerName, seasonNumber, NO_MATCH);
    }

    public Optional<MatchReference> match() {
        return Optional.ofNullable(matchReference);
    }

    private static void requireTeamNameNotBlank(String teamName) {
        if (teamName.isBlank()) {
            throw new IllegalArgumentException("team name must not be blank");
        }
    }

    private static void requireSeasonFromOne(int seasonNumber) {
        if (seasonNumber < FIRST_SEASON) {
            throw new IllegalArgumentException("season number starts from " + FIRST_SEASON + ", was "
                    + seasonNumber);
        }
    }
}
