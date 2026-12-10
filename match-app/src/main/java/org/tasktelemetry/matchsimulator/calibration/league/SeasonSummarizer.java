package org.tasktelemetry.matchsimulator.calibration.league;

import java.util.List;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.league.generation.LeagueProfile;
import org.tasktelemetry.matchsimulator.league.management.SquadStrengthMeter;
import org.tasktelemetry.matchsimulator.league.model.Cup;
import org.tasktelemetry.matchsimulator.league.model.CupDecision;
import org.tasktelemetry.matchsimulator.league.model.CupTie;
import org.tasktelemetry.matchsimulator.league.model.CupTurnResult;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.transition.MovementKind;
import org.tasktelemetry.matchsimulator.league.transition.MovementPlanner;
import org.tasktelemetry.matchsimulator.league.transition.SeasonMovements;
import org.tasktelemetry.matchsimulator.league.transition.TeamMovement;

public final class SeasonSummarizer {

    private final MovementPlanner movementPlanner;
    private final SquadStrengthMeter strengthMeter;
    private final EvolutionMeasurer evolutionMeasurer;

    public SeasonSummarizer(MovementPlanner movementPlanner, SquadStrengthMeter strengthMeter) {
        this(movementPlanner, strengthMeter, defaultEvolutionMeasurer());
    }

    public SeasonSummarizer(MovementPlanner movementPlanner, SquadStrengthMeter strengthMeter,
            EvolutionMeasurer evolutionMeasurer) {
        this.movementPlanner = Objects.requireNonNull(movementPlanner, "movement planner must not be null");
        this.strengthMeter = Objects.requireNonNull(strengthMeter, "strength meter must not be null");
        this.evolutionMeasurer = Objects.requireNonNull(evolutionMeasurer, "evolution measurer must not be null");
    }

    private static EvolutionMeasurer defaultEvolutionMeasurer() {
        LeagueProfile profile = LeagueProfile.defaults();
        return EvolutionMeasurer.forProfile(profile);
    }

    public EvolutionMeasure measureEvolution(int seasonNumber, Season finished, Season next) {
        return evolutionMeasurer.measure(seasonNumber, finished, next);
    }

    public SeasonSummary summarize(int seasonNumber, Season finished) {
        Objects.requireNonNull(finished, "finished season must not be null");
        League league = finished.league();
        SeasonMovements movements = movementPlanner.plan(finished);
        int promoted = countMovements(movements, MovementKind.PROMOTED);
        int relegated = countMovements(movements, MovementKind.RELEGATED);
        List<DivisionStrength> strengths = divisionStrengthsOf(league);
        int topDivisionSize = league.groups().get(0).teams().size();
        int strongestInTopDivision = countStrongestInTopDivision(league, topDivisionSize);
        Cup cup = finished.cup();
        String winner = cup.winner().orElseThrow();
        String winnerDivision = divisionOf(league, winner);
        int ties = countTies(cup);
        int extraTimeTies = countTiesDecidedIn(cup, CupDecision.EXTRA_TIME);
        int penaltyTies = countTiesDecidedIn(cup, CupDecision.PENALTIES);
        return new SeasonSummary(seasonNumber, league.seed(), promoted, relegated, strengths, topDivisionSize,
                strongestInTopDivision, winner, winnerDivision, ties, extraTimeTies, penaltyTies);
    }

    private int countMovements(SeasonMovements movements, MovementKind kind) {
        long count = movements.movements().stream()
                .map(TeamMovement::kind)
                .filter(movementKind -> movementKind == kind)
                .count();
        return (int) count;
    }

    private List<DivisionStrength> divisionStrengthsOf(League league) {
        return league.groups().stream()
                .map(this::strengthOf)
                .toList();
    }

    private DivisionStrength strengthOf(LeagueGroup group) {
        double mean = group.teams().stream()
                .map(LeagueTeam::squad)
                .mapToDouble(strengthMeter::strengthOf)
                .average()
                .orElseThrow();
        String groupId = group.groupId();
        return new DivisionStrength(groupId, mean);
    }

    private int countStrongestInTopDivision(League league, int count) {
        List<Squad> squads = league.groups().stream()
                .flatMap(group -> group.teams().stream())
                .map(LeagueTeam::squad)
                .toList();
        List<Squad> strongest = strengthMeter.strongestFirst(squads).subList(0, count);
        List<String> topDivisionNames = league.groups().get(0).teamNames();
        long inTopDivision = strongest.stream()
                .filter(squad -> topDivisionNames.contains(squad.name()))
                .count();
        return (int) inTopDivision;
    }

    private String divisionOf(League league, String team) {
        return league.groups().stream()
                .filter(group -> group.teamNames().contains(team))
                .map(LeagueGroup::groupId)
                .findFirst()
                .orElseThrow();
    }

    private int countTies(Cup cup) {
        return cup.closedTurns().stream()
                .mapToInt(turn -> turn.ties().size())
                .sum();
    }

    private int countTiesDecidedIn(Cup cup, CupDecision decision) {
        long count = cup.closedTurns().stream()
                .map(CupTurnResult::ties)
                .flatMap(List::stream)
                .map(CupTie::decision)
                .filter(tieDecision -> tieDecision == decision)
                .count();
        return (int) count;
    }
}
