package org.tasktelemetry.matchsimulator.league.economy.clubsize;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.league.economy.ClubSizeTrack;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.Season;

public final class ClubSizeLogFormatter {

    public static final String SEPARATOR = ";";
    public static final String GAME_COLUMN = "partita";
    public static final String SEASON_COLUMN = "stagione";
    public static final String TEAM_COLUMN = "squadra";
    public static final String SERIES_COLUMN = "serie";
    public static final String EXPECTED_POSITION_COLUMN = "posizione_prevista";
    public static final String FINAL_POSITION_COLUMN = "posizione_finale";
    public static final String GAP_COLUMN = "scarto";
    public static final String PROMOTED_COLUMN = "promossa";
    public static final String PREVIOUS_SIZE_COLUMN = "dimensione_prima";
    public static final String SIZE_COLUMN = "dimensione_dopo";
    public static final String CHANGE_COLUMN = "cambio";
    public static final String REASON_COLUMN = "motivo";
    public static final String SEASONS_BELOW_COLUMN = "stagioni_sotto_attese";
    public static final String SEASONS_LARGE_LOWEST_COLUMN = "stagioni_grande_serie_bassa";

    private static final String NO_VALUE = "";
    private static final String YES = "si";
    private static final String NO = "no";
    private static final String GROWS = "CRESCE";
    private static final String SHRINKS = "SCENDE";
    private static final String STAYS = "RESTA";

    private ClubSizeLogFormatter() {
    }

    public static ClubSizeLogFormatter standard() {
        return new ClubSizeLogFormatter();
    }

    public String header() {
        List<String> columns = List.of(GAME_COLUMN, SEASON_COLUMN, TEAM_COLUMN, SERIES_COLUMN,
                EXPECTED_POSITION_COLUMN, FINAL_POSITION_COLUMN, GAP_COLUMN, PROMOTED_COLUMN, PREVIOUS_SIZE_COLUMN,
                SIZE_COLUMN, CHANGE_COLUMN, REASON_COLUMN, SEASONS_BELOW_COLUMN, SEASONS_LARGE_LOWEST_COLUMN);
        return String.join(SEPARATOR, columns);
    }

    public List<String> rowsOf(Season finished, ClubSizeReview review) {
        Objects.requireNonNull(finished, "finished season must not be null");
        Objects.requireNonNull(review, "club size review must not be null");
        Map<String, String> seriesByTeam = seriesByTeamOf(finished);
        long gameId = finished.league().seed();
        int seasonNumber = finished.seasonNumber();
        List<String> rows = new ArrayList<>();
        for (Map.Entry<String, ClubSizeVerdict> entry : review.verdictByTeam().entrySet()) {
            String teamName = entry.getKey();
            String series = seriesByTeam.get(teamName);
            String row = rowOf(gameId, seasonNumber, teamName, series, entry.getValue());
            rows.add(row);
        }
        return rows;
    }

    private Map<String, String> seriesByTeamOf(Season season) {
        Map<String, String> seriesByTeam = new LinkedHashMap<>();
        for (LeagueGroup group : season.league().groups()) {
            for (String teamName : group.teamNames()) {
                seriesByTeam.put(teamName, group.division());
            }
        }
        return seriesByTeam;
    }

    private String rowOf(long gameId, int seasonNumber, String teamName, String series, ClubSizeVerdict verdict) {
        ClubSeasonOutcome outcome = verdict.outcome();
        ClubSizeTrack track = verdict.track();
        String game = String.valueOf(gameId);
        String season = String.valueOf(seasonNumber);
        String expectedPosition = expectedPositionOf(outcome);
        String finalPosition = String.valueOf(outcome.finalPosition());
        String gap = gapOf(outcome);
        String promoted = yesOrNo(outcome.promoted());
        String previousSize = verdict.previousSize().name();
        String size = verdict.size().name();
        String change = changeOf(verdict);
        String reason = verdict.reason().name();
        String seasonsBelow = String.valueOf(track.seasonsFarBelowExpectations());
        String seasonsLargeInLowest = String.valueOf(track.seasonsLargeInLowestSeries());
        List<String> fields = List.of(game, season, teamName, series, expectedPosition, finalPosition, gap,
                promoted, previousSize, size, change, reason, seasonsBelow, seasonsLargeInLowest);
        return String.join(SEPARATOR, fields);
    }

    private String expectedPositionOf(ClubSeasonOutcome outcome) {
        if (!outcome.hasExpectation()) {
            return NO_VALUE;
        }
        return String.valueOf(outcome.expectedPosition());
    }

    private String gapOf(ClubSeasonOutcome outcome) {
        if (!outcome.hasExpectation()) {
            return NO_VALUE;
        }
        int gap = outcome.finalPosition() - outcome.expectedPosition();
        return String.valueOf(gap);
    }

    private String yesOrNo(boolean value) {
        return value ? YES : NO;
    }

    private String changeOf(ClubSizeVerdict verdict) {
        int direction = verdict.size().compareTo(verdict.previousSize());
        if (direction > 0) {
            return GROWS;
        }
        if (direction < 0) {
            return SHRINKS;
        }
        return STAYS;
    }
}
