package org.tasktelemetry.matchsimulator.league.economy;

import java.util.List;

import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.standings.Standings;
import org.tasktelemetry.matchsimulator.league.standings.StandingsCalculator;
import org.tasktelemetry.matchsimulator.league.standings.StandingsRow;

final class StandingsBeforeRound {

    private final List<StandingsRow> rows;

    private StandingsBeforeRound(List<StandingsRow> rows) {
        this.rows = rows;
    }

    static StandingsBeforeRound of(StandingsCalculator calculator, Season season, LeagueGroup group, int round) {
        int previousRounds = round - 1;
        Standings standings = calculator.calculateThroughRound(season, group, previousRounds);
        return new StandingsBeforeRound(standings.rows());
    }

    int teamCount() {
        return rows.size();
    }

    int positionOf(String teamName) {
        StandingsRow row = rowOf(teamName);
        return row.position();
    }

    int pointsOf(String teamName) {
        StandingsRow row = rowOf(teamName);
        return row.points();
    }

    private StandingsRow rowOf(String teamName) {
        return rows.stream()
                .filter(row -> row.teamName().equals(teamName))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("team not in the standings: " + teamName));
    }
}
