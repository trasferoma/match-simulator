package org.tasktelemetry.matchsimulator.league.transition;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.model.TeamTier;
import org.tasktelemetry.matchsimulator.league.standings.Standings;
import org.tasktelemetry.matchsimulator.league.standings.StandingsCalculator;
import org.tasktelemetry.matchsimulator.league.standings.StandingsRow;

public final class MovementPlanner {

    private final MovementProfile profile;
    private final StandingsCalculator standingsCalculator;

    public MovementPlanner() {
        MovementProfile defaultProfile = MovementProfile.defaults();
        this.profile = defaultProfile;
        this.standingsCalculator = new StandingsCalculator();
    }

    public MovementPlanner(MovementProfile profile, StandingsCalculator standingsCalculator) {
        this.profile = Objects.requireNonNull(profile, "movement profile must not be null");
        this.standingsCalculator = Objects.requireNonNull(standingsCalculator,
                "standings calculator must not be null");
    }

    public SeasonMovements plan(Season finished) {
        List<Series> series = rankSeries(finished);
        return movementsBetween(series);
    }

    public NewGroupsPlan planGroups(Season finished) {
        List<Series> series = rankSeries(finished);
        SeasonMovements movements = movementsBetween(series);
        List<PlannedGroup> groups = new ArrayList<>();
        for (Series current : series) {
            PlannedGroup group = plannedGroupOf(current, movements);
            groups.add(group);
        }
        return new NewGroupsPlan(groups);
    }

    private List<Series> rankSeries(Season finished) {
        Objects.requireNonNull(finished, "finished season must not be null");
        requireFinished(finished);
        List<LeagueGroup> groups = finished.league().groups();
        requireOneGroupPerSeries(groups);
        List<Series> series = new ArrayList<>();
        for (LeagueGroup group : groups) {
            Standings standings = standingsCalculator.calculate(finished, group);
            Series ranked = new Series(group, standings.rows());
            series.add(ranked);
        }
        return series;
    }

    private SeasonMovements movementsBetween(List<Series> series) {
        List<TeamMovement> movements = new ArrayList<>();
        for (int upperIndex = 0; upperIndex < series.size() - 1; upperIndex++) {
            Series upper = series.get(upperIndex);
            Series lower = series.get(upperIndex + 1);
            List<TeamMovement> acrossBoundary = movementsAcrossBoundary(upper, lower);
            movements.addAll(acrossBoundary);
        }
        return new SeasonMovements(movements);
    }

    private List<TeamMovement> movementsAcrossBoundary(Series upper, Series lower) {
        int count = profile.promotedPerBoundary();
        requireCountFitsTheSeries(count, upper);
        List<StandingsRow> relegatedRows = upper.bottomRows(count);
        List<StandingsRow> promotedRows = lower.topRows(count);
        List<TeamMovement> relegated = movementsOf(relegatedRows, upper, lower, MovementKind.RELEGATED);
        List<TeamMovement> promoted = movementsOf(promotedRows, lower, upper, MovementKind.PROMOTED);
        List<TeamMovement> movements = new ArrayList<>(relegated);
        movements.addAll(promoted);
        return movements;
    }

    private List<TeamMovement> movementsOf(List<StandingsRow> rows, Series from, Series to, MovementKind kind) {
        List<TeamMovement> movements = new ArrayList<>();
        for (StandingsRow row : rows) {
            TeamMovement movement = new TeamMovement(row.teamName(), from.division(), to.division(),
                    row.position(), kind);
            movements.add(movement);
        }
        return movements;
    }

    private PlannedGroup plannedGroupOf(Series series, SeasonMovements movements) {
        String division = series.division();
        List<PlannedTeam> stayers = stayersOf(series, movements);
        List<PlannedTeam> arrivingFromAbove = arrivalsOf(division, MovementKind.RELEGATED,
                profile.tierOfRelegated(), movements);
        List<PlannedTeam> arrivingFromBelow = arrivalsOf(division, MovementKind.PROMOTED,
                profile.tierOfPromoted(), movements);
        List<PlannedTeam> teams = new ArrayList<>(stayers);
        teams.addAll(arrivingFromAbove);
        teams.addAll(arrivingFromBelow);
        return new PlannedGroup(division, teams);
    }

    private List<PlannedTeam> stayersOf(Series series, SeasonMovements movements) {
        List<PlannedTeam> stayers = new ArrayList<>();
        for (LeagueTeam team : series.group().teams()) {
            boolean changesSeries = movements.movementOf(team.name()).isPresent();
            if (!changesSeries) {
                PlannedTeam stayer = new PlannedTeam(team.name(), team.tier());
                stayers.add(stayer);
            }
        }
        return stayers;
    }

    private List<PlannedTeam> arrivalsOf(String division, MovementKind kind, TeamTier newTier,
            SeasonMovements movements) {
        List<PlannedTeam> arrivals = new ArrayList<>();
        for (TeamMovement movement : movements.movements()) {
            boolean arrivesHere = movement.kind() == kind && movement.toDivision().equals(division);
            if (arrivesHere) {
                PlannedTeam arrival = new PlannedTeam(movement.teamName(), newTier);
                arrivals.add(arrival);
            }
        }
        return arrivals;
    }

    private void requireFinished(Season season) {
        if (!season.isOver()) {
            throw new IllegalStateException("movements need a finished season, but only "
                    + season.closedRoundCount() + " rounds are closed");
        }
    }

    private void requireOneGroupPerSeries(List<LeagueGroup> groups) {
        Set<String> seen = new LinkedHashSet<>();
        for (LeagueGroup group : groups) {
            if (!seen.add(group.division())) {
                throw new IllegalStateException("movements are not defined for series " + group.division()
                        + ": it has more than one group");
            }
        }
    }

    private void requireCountFitsTheSeries(int count, Series series) {
        int teamCount = series.rows().size();
        boolean atLeastOne = count >= 1;
        boolean atMostHalf = count * 2 <= teamCount;
        if (!atLeastOne || !atMostHalf) {
            throw new IllegalArgumentException("teams moving per boundary must be at least 1 and at most half of the "
                    + teamCount + " teams of series " + series.division() + ", was " + count);
        }
    }

    private record Series(LeagueGroup group, List<StandingsRow> rows) {

        String division() {
            return group.division();
        }

        List<StandingsRow> topRows(int count) {
            return rows.subList(0, count);
        }

        List<StandingsRow> bottomRows(int count) {
            return rows.subList(rows.size() - count, rows.size());
        }
    }
}
