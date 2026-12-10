package org.tasktelemetry.matchsimulator.league.management;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

import org.tasktelemetry.matchsimulator.league.model.Cup;
import org.tasktelemetry.matchsimulator.league.model.CupTie;
import org.tasktelemetry.matchsimulator.league.model.CupTurnResult;
import org.tasktelemetry.matchsimulator.league.transition.SeasonMovements;
import org.tasktelemetry.matchsimulator.league.transition.TeamMovement;

public final class MilestoneApprovalRule {

    private static final List<String> NO_ARGUMENTS = List.of();

    private final MilestoneProfile profile;

    public MilestoneApprovalRule(MilestoneProfile profile) {
        this.profile = Objects.requireNonNull(profile, "milestone profile must not be null");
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

    public Optional<ApprovalChange> ofSeasonEnd(SeasonMovements movements, String userTeam) {
        Objects.requireNonNull(movements, "season movements must not be null");
        Objects.requireNonNull(userTeam, "user team must not be null");
        Optional<TeamMovement> movement = movements.movementOf(userTeam);
        return movement.flatMap(this::changeOfMovement);
    }

    private Optional<ApprovalChange> changeOfMovement(TeamMovement movement) {
        List<String> arrivalSeries = List.of(movement.toDivision());
        return switch (movement.kind()) {
            case PROMOTED -> changeOf(ApprovalReason.PROMOTION, profile.promotionTenths(), arrivalSeries);
            case RELEGATED -> changeOf(ApprovalReason.RELEGATION, profile.relegationTenths(), arrivalSeries);
            case STAYED -> Optional.empty();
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
