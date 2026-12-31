package org.tasktelemetry.matchsimulator.league.management.message;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

import org.tasktelemetry.matchsimulator.league.economy.SeriesLadder;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.standings.Standings;
import org.tasktelemetry.matchsimulator.league.standings.StandingsCalculator;

public final class LeagueTitleRule {

    private static final int CHAMPION_POSITION = 1;

    private final StandingsCalculator standingsCalculator;

    public LeagueTitleRule(StandingsCalculator standingsCalculator) {
        this.standingsCalculator = Objects.requireNonNull(standingsCalculator,
                "standings calculator must not be null");
    }

    Optional<ManagementMessage> ofFinishedSeason(Season season, String userTeam) {
        if (!season.isOver() || !isTopSeriesChampion(season, userTeam)) {
            return Optional.empty();
        }
        ManagementMessage title = new ManagementMessage(ManagementMessageReason.LEAGUE_WON, List.of());
        return Optional.of(title);
    }

    private boolean isTopSeriesChampion(Season season, String userTeam) {
        SeriesLadder ladder = SeriesLadder.of(season.league());
        LeagueGroup group = ladder.groupOf(userTeam);
        return ladder.isTopSeries(group) && isFirstOf(season, group, userTeam);
    }

    private boolean isFirstOf(Season season, LeagueGroup group, String userTeam) {
        Standings standings = standingsCalculator.calculate(season, group);
        return standings.rows().stream()
                .anyMatch(row -> row.position() == CHAMPION_POSITION && row.teamName().equals(userTeam));
    }
}
