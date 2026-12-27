package org.tasktelemetry.matchsimulator.league.transition;

import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;

import org.tasktelemetry.matchsimulator.league.model.Cup;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.standings.Standings;
import org.tasktelemetry.matchsimulator.league.standings.StandingsCalculator;
import org.tasktelemetry.matchsimulator.league.standings.StandingsRow;

public final class SeasonReviewer {

    private static final int NO_TURN = 0;
    private static final int NO_SURVIVORS = 0;

    private final MovementPlanner movementPlanner;
    private final StandingsCalculator standingsCalculator;

    public SeasonReviewer(MovementPlanner movementPlanner, StandingsCalculator standingsCalculator) {
        this.movementPlanner = Objects.requireNonNull(movementPlanner, "movement planner must not be null");
        this.standingsCalculator = Objects.requireNonNull(standingsCalculator,
                "standings calculator must not be null");
    }

    public static SeasonReviewer standard() {
        StandingsCalculator standingsCalculator = new StandingsCalculator();
        MovementProfile movementProfile = MovementProfile.defaults();
        MovementPlanner movementPlanner = new MovementPlanner(movementProfile, standingsCalculator);
        return new SeasonReviewer(movementPlanner, standingsCalculator);
    }

    public SeasonReview review(Season finished) {
        Objects.requireNonNull(finished, "finished season must not be null");
        String userTeam = requireUserTeam(finished);
        SeasonMovements movements = movementPlanner.plan(finished);
        LeagueGroup group = findGroupOf(finished.league(), userTeam);
        int finalPosition = findFinalPosition(finished, group, userTeam);
        MovementKind userMovement = findMovementKind(movements, userTeam);
        String destinationDivision = findDestinationDivision(movements, userTeam, group.division());
        Cup playedCup = finished.cup();
        CupSummary cup = cupSummaryOf(playedCup, userTeam);
        return new SeasonReview(userTeam, group.division(), finalPosition, userMovement, destinationDivision, cup,
                movements);
    }

    private String requireUserTeam(Season season) {
        return season.league().userTeam()
                .orElseThrow(() -> new IllegalArgumentException("a season review needs a user team"));
    }

    private LeagueGroup findGroupOf(League league, String team) {
        return league.groups().stream()
                .filter(group -> group.teamNames().contains(team))
                .findFirst()
                .orElseThrow();
    }

    private int findFinalPosition(Season season, LeagueGroup group, String team) {
        Standings standings = standingsCalculator.calculate(season, group);
        return standings.rows().stream()
                .filter(row -> row.teamName().equals(team))
                .mapToInt(StandingsRow::position)
                .findFirst()
                .orElseThrow();
    }

    private MovementKind findMovementKind(SeasonMovements movements, String team) {
        return movements.movementOf(team)
                .map(TeamMovement::kind)
                .orElse(MovementKind.STAYED);
    }

    private String findDestinationDivision(SeasonMovements movements, String team, String currentDivision) {
        return movements.movementOf(team)
                .map(TeamMovement::toDivision)
                .orElse(currentDivision);
    }

    CupSummary cupSummaryOf(Cup cup, String team) {
        if (!cup.isScheduled()) {
            return new CupSummary(CupResultKind.NOT_IN_CUP, NO_TURN, NO_SURVIVORS);
        }
        OptionalInt turnOfDefeat = cup.eliminationTurnOf(team);
        if (turnOfDefeat.isEmpty()) {
            return new CupSummary(CupResultKind.WINNER, NO_TURN, NO_SURVIVORS);
        }
        int turn = turnOfDefeat.getAsInt();
        int survivorsAtStart = cup.closedTurns().get(turn - 1).survivorsAtStart();
        return new CupSummary(CupResultKind.ELIMINATED, turn, survivorsAtStart);
    }
}
