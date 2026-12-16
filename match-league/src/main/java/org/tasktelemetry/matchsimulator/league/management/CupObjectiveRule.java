package org.tasktelemetry.matchsimulator.league.management;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.stream.IntStream;

import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.league.model.Cup;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;

public final class CupObjectiveRule {

    private static final int FIRST_TURN = 1;
    private static final int MILLESIMS = 1000;
    private static final double TWO_VENUES = 2.0;

    private final SquadStrengthMeter strengthMeter;
    private final ExpectedResultModel expectedResultModel;
    private final MilestoneProfile profile;

    public CupObjectiveRule(SquadStrengthMeter strengthMeter, ExpectedResultModel expectedResultModel,
            MilestoneProfile profile) {
        this.strengthMeter = Objects.requireNonNull(strengthMeter, "strength meter must not be null");
        this.expectedResultModel = Objects.requireNonNull(expectedResultModel,
                "expected result model must not be null");
        this.profile = Objects.requireNonNull(profile, "milestone profile must not be null");
    }

    public static CupObjectiveRule standard() {
        SquadStrengthMeter strengthMeter = new SquadStrengthMeter();
        ExpectedResultModel expectedResultModel = ExpectedResultModel.standard();
        MilestoneProfile milestones = ManagementProfile.defaults().milestones();
        return new CupObjectiveRule(strengthMeter, expectedResultModel, milestones);
    }

    public Optional<CupObjective> objectiveOf(League league, Cup cup, String userTeam) {
        Optional<CupObjective> computed = computedObjectiveOf(league, cup, userTeam);
        return computed.filter(objective -> !isOnlyTakingPart(objective));
    }

    public Optional<CupObjective> computedObjectiveOf(League league, Cup cup, String userTeam) {
        Objects.requireNonNull(league, "league must not be null");
        Objects.requireNonNull(cup, "cup must not be null");
        Objects.requireNonNull(userTeam, "user team must not be null");
        Squad userSquad = squadOf(league, userTeam);
        if (!cup.isScheduled()) {
            return Optional.empty();
        }
        int teamCount = teamCountOf(league);
        int turnCount = turnCountOf(cup);
        List<Double> reachProbabilities = reachProbabilitiesOfTheUser(league, userSquad, userTeam, teamCount,
                turnCount);
        CupObjective objective = objectiveReachingTheThreshold(teamCount, turnCount, reachProbabilities);
        return Optional.of(objective);
    }

    public double reachProbabilityOf(League league, Cup cup, String userTeam, int turn) {
        Objects.requireNonNull(league, "league must not be null");
        Objects.requireNonNull(cup, "cup must not be null");
        Objects.requireNonNull(userTeam, "user team must not be null");
        Squad userSquad = squadOf(league, userTeam);
        requireTurnOfAScheduledCupOrTheOneAfterTheFinal(cup, turn);
        int teamCount = teamCountOf(league);
        int turnCount = turnCountOf(cup);
        List<Double> reachProbabilities = reachProbabilitiesOfTheUser(league, userSquad, userTeam, teamCount,
                turnCount);
        return reachProbabilities.get(turn - FIRST_TURN);
    }

    public OptionalInt reachedTurnOf(Cup cup, String userTeam) {
        Objects.requireNonNull(cup, "cup must not be null");
        Objects.requireNonNull(userTeam, "user team must not be null");
        OptionalInt eliminationTurn = cup.eliminationTurnOf(userTeam);
        if (eliminationTurn.isPresent()) {
            return eliminationTurn;
        }
        boolean userWonTheCup = cup.winner()
                .filter(userTeam::equals)
                .isPresent();
        int turnAfterTheFinal = cup.turnCount() + 1;
        return userWonTheCup ? OptionalInt.of(turnAfterTheFinal) : OptionalInt.empty();
    }

    private void requireTurnOfAScheduledCupOrTheOneAfterTheFinal(Cup cup, int turn) {
        int turnAfterTheFinal = cup.turnCount() + 1;
        if (!cup.isScheduled() || turn < FIRST_TURN || turn > turnAfterTheFinal) {
            throw new IllegalArgumentException("turn " + turn + " is not a turn of a scheduled cup of "
                    + cup.turnCount() + " turns, nor the one after the final");
        }
    }

    private List<Double> reachProbabilitiesOfTheUser(League league, Squad userSquad, String userTeam,
            int teamCount, int turnCount) {
        double userStrength = strengthOf(userSquad);
        List<Double> opponentStrengths = opponentStrengthsStrongestFirst(league, userTeam);
        List<Double> winProbabilities = winProbabilitiesOf(userStrength, opponentStrengths, teamCount, turnCount);
        return reachProbabilitiesOf(winProbabilities);
    }

    private boolean isOnlyTakingPart(CupObjective objective) {
        return objective.targetTurn() == FIRST_TURN;
    }

    private Squad squadOf(League league, String teamName) {
        LeagueTeam team = league.teamNamed(teamName);
        return team.squad();
    }

    private double strengthOf(Squad squad) {
        return strengthMeter.strengthOf(squad);
    }

    private List<Double> opponentStrengthsStrongestFirst(League league, String userTeam) {
        List<Squad> opponents = league.groups().stream()
                .flatMap(group -> group.teams().stream())
                .filter(team -> !team.name().equals(userTeam))
                .map(LeagueTeam::squad)
                .toList();
        List<Squad> strongestFirst = strengthMeter.strongestFirst(opponents);
        return strongestFirst.stream()
                .map(this::strengthOf)
                .toList();
    }

    private int turnCountOf(Cup cup) {
        return cup.turnCount();
    }

    private int teamCountOf(League league) {
        return league.groups().stream()
                .mapToInt(group -> group.teams().size())
                .sum();
    }

    private List<Double> winProbabilitiesOf(double userStrength, List<Double> opponentStrengths, int teamCount,
            int turnCount) {
        return IntStream.rangeClosed(FIRST_TURN, turnCount)
                .map(turn -> CupObjective.survivorsAtStart(teamCount, turnCount, turn))
                .mapToObj(survivors -> winProbabilityAgainstTheStrongest(userStrength, opponentStrengths, survivors))
                .toList();
    }

    private double winProbabilityAgainstTheStrongest(double userStrength, List<Double> opponentStrengths,
            int survivors) {
        double averageOpponent = averageOfTheStrongest(opponentStrengths, survivors);
        double atHome = expectedResultModel.expectedScore(userStrength, averageOpponent, true);
        double away = expectedResultModel.expectedScore(userStrength, averageOpponent, false);
        return (atHome + away) / TWO_VENUES;
    }

    private double averageOfTheStrongest(List<Double> opponentStrengths, int survivors) {
        return opponentStrengths.stream()
                .limit(survivors)
                .mapToDouble(Double::doubleValue)
                .average()
                .orElseThrow();
    }

    private List<Double> reachProbabilitiesOf(List<Double> winProbabilities) {
        List<Double> reachProbabilities = new ArrayList<>();
        double probability = 1.0;
        reachProbabilities.add(probability);
        for (double winProbability : winProbabilities) {
            probability = probability * winProbability;
            reachProbabilities.add(probability);
        }
        return reachProbabilities;
    }

    private CupObjective objectiveReachingTheThreshold(int teamCount, int turnCount,
            List<Double> reachProbabilities) {
        int targetTurn = targetTurnOf(reachProbabilities);
        double targetReachProbability = reachProbabilities.get(targetTurn - 1);
        return new CupObjective(teamCount, turnCount, targetTurn, targetReachProbability);
    }

    private int targetTurnOf(List<Double> reachProbabilities) {
        double minReachProbability = profile.cupTargetMinReachProbability();
        long thresholdMillesims = millesimsOf(minReachProbability);
        List<Long> reachMillesims = reachProbabilities.stream()
                .map(this::millesimsOf)
                .toList();
        return IntStream.rangeClosed(FIRST_TURN, reachMillesims.size())
                .filter(turn -> reachMillesims.get(turn - 1) >= thresholdMillesims)
                .max()
                .orElseThrow();
    }

    private long millesimsOf(double probability) {
        return Math.round(probability * MILLESIMS);
    }
}
