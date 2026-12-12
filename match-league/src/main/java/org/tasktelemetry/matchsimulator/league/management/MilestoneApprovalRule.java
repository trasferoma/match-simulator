package org.tasktelemetry.matchsimulator.league.management;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;

import org.tasktelemetry.matchsimulator.league.model.Cup;
import org.tasktelemetry.matchsimulator.league.model.CupTie;
import org.tasktelemetry.matchsimulator.league.model.CupTurnResult;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.transition.SeasonMovements;
import org.tasktelemetry.matchsimulator.league.transition.TeamMovement;

public final class MilestoneApprovalRule {

    private static final List<String> NO_ARGUMENTS = List.of();

    private final MilestoneProfile profile;
    private final CupObjectiveRule cupObjectiveRule;

    public MilestoneApprovalRule(MilestoneProfile profile, CupObjectiveRule cupObjectiveRule) {
        this.profile = Objects.requireNonNull(profile, "milestone profile must not be null");
        this.cupObjectiveRule = Objects.requireNonNull(cupObjectiveRule, "cup objective rule must not be null");
    }

    public Optional<ApprovalChange> ofCupTurn(Cup cup, CupTurnResult turn, String userTeam) {
        Objects.requireNonNull(cup, "cup must not be null");
        Objects.requireNonNull(turn, "cup turn must not be null");
        Objects.requireNonNull(userTeam, "user team must not be null");
        boolean userWonTheTurn = userWon(turn, userTeam);
        if (!userWonTheTurn) {
            return Optional.empty();
        }
        if (turn.turn() == cup.turnCount()) {
            return changeOf(ApprovalReason.CUP_WON, profile.cupWonTenths(), NO_ARGUMENTS);
        }
        if (turn.turn() == cup.turnCount() - 1) {
            return changeOf(ApprovalReason.CUP_FINAL_REACHED, profile.cupFinalReachedTenths(), NO_ARGUMENTS);
        }
        return Optional.empty();
    }

    public Optional<ApprovalChange> ofCupObjective(League league, Cup cup, CupTurnResult turn, CupTie userTie,
            String userTeam) {
        Objects.requireNonNull(turn, "cup turn must not be null");
        Objects.requireNonNull(userTie, "user tie must not be null");
        Optional<CupObjective> objective = cupObjectiveOf(league, cup, userTeam);
        OptionalInt reachedTurn = turnReachedWhenTheCupEndsIn(cup, turn, userTie, userTeam);
        if (objective.isEmpty() || reachedTurn.isEmpty()) {
            return Optional.empty();
        }
        CupObjective presentObjective = objective.get();
        int presentReachedTurn = reachedTurn.getAsInt();
        return changeOfCupObjective(presentObjective, presentReachedTurn);
    }

    public Optional<ApprovalChange> ofSeasonEnd(SeasonMovements movements, String userTeam) {
        Objects.requireNonNull(movements, "season movements must not be null");
        Objects.requireNonNull(userTeam, "user team must not be null");
        Optional<TeamMovement> movement = movements.movementOf(userTeam);
        return movement.flatMap(this::changeOfMovement);
    }

    boolean cupObjectiveSatisfied(League league, Cup cup, String userTeam) {
        Optional<CupObjective> objective = cupObjectiveOf(league, cup, userTeam);
        if (objective.isEmpty()) {
            return true;
        }
        OptionalInt reachedTurn = cupObjectiveRule.reachedTurnOf(cup, userTeam);
        if (reachedTurn.isEmpty()) {
            return false;
        }
        CupObjective target = objective.get();
        int reached = reachedTurn.getAsInt();
        return target.verdictOf(reached) != ObjectiveVerdict.BELOW;
    }

    private Optional<ApprovalChange> changeOfMovement(TeamMovement movement) {
        List<String> arrivalSeries = List.of(movement.toDivision());
        return switch (movement.kind()) {
            case PROMOTED -> changeOf(ApprovalReason.PROMOTION, profile.promotionTenths(), arrivalSeries);
            case RELEGATED -> changeOf(ApprovalReason.RELEGATION, profile.relegationTenths(), arrivalSeries);
            case STAYED -> Optional.empty();
        };
    }

    private Optional<CupObjective> cupObjectiveOf(League league, Cup cup, String userTeam) {
        return cupObjectiveRule.objectiveOf(league, cup, userTeam);
    }

    private OptionalInt turnReachedWhenTheCupEndsIn(Cup cup, CupTurnResult turn, CupTie userTie, String userTeam) {
        boolean userWonTheTie = userTie.winner().equals(userTeam);
        if (!userWonTheTie) {
            return OptionalInt.of(turn.turn());
        }
        boolean isTheFinal = turn.turn() == cup.turnCount();
        int turnAfterTheFinal = cup.turnCount() + 1;
        return isTheFinal ? OptionalInt.of(turnAfterTheFinal) : OptionalInt.empty();
    }

    private Optional<ApprovalChange> changeOfCupObjective(CupObjective objective, int reachedTurn) {
        ObjectiveVerdict verdict = objective.verdictOf(reachedTurn);
        int reachedSurvivors = objective.survivorsAtStartOf(reachedTurn);
        int targetTurn = objective.targetTurn();
        int targetSurvivors = objective.survivorsAtStartOf(targetTurn);
        String reachedSurvivorsText = String.valueOf(reachedSurvivors);
        String targetSurvivorsText = String.valueOf(targetSurvivors);
        List<String> arguments = List.of(reachedSurvivorsText, targetSurvivorsText);
        return switch (verdict) {
            case ABOVE -> changeOf(ApprovalReason.CUP_TARGET_ABOVE, profile.cupTargetAboveTenths(), arguments);
            case ON -> changeOf(ApprovalReason.CUP_TARGET_ON, profile.cupTargetOnTenths(), arguments);
            case BELOW -> changeOf(ApprovalReason.CUP_TARGET_BELOW, profile.cupTargetBelowTenths(), arguments);
        };
    }

    private boolean userWon(CupTurnResult turn, String userTeam) {
        return turn.ties().stream()
                .map(CupTie::winner)
                .anyMatch(userTeam::equals);
    }

    private Optional<ApprovalChange> changeOf(ApprovalReason reason, int deltaTenths, List<String> arguments) {
        if (deltaTenths == 0) {
            return Optional.empty();
        }
        ApprovalChange change = new ApprovalChange(reason, deltaTenths, arguments);
        return Optional.of(change);
    }
}
