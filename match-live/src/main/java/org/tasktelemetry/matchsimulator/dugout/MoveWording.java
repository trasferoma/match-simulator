package org.tasktelemetry.matchsimulator.dugout;

import java.util.List;
import java.util.stream.Collectors;

import org.tasktelemetry.matchsimulator.engine.event.Deployment;
import org.tasktelemetry.matchsimulator.engine.intervention.Intervention;
import org.tasktelemetry.matchsimulator.engine.intervention.Intervention.SectorShift;
import org.tasktelemetry.matchsimulator.engine.intervention.InterventionResult;
import org.tasktelemetry.matchsimulator.engine.intervention.RefusalReason;
import org.tasktelemetry.matchsimulator.message.UserMessages;

final class MoveWording {

    private static final String SHIFT_SEPARATOR = ", ";

    private final UserMessages messages;

    MoveWording(UserMessages messages) {
        this.messages = messages;
    }

    String describe(Intervention move) {
        return switch (move) {
            case Intervention.StyleChange change -> describeStyle(change);
            case Intervention.VoluntarySubstitution substitution -> describeSubstitution(substitution);
            case Intervention.SectorMove sectorMove -> describeSectorMove(sectorMove);
            case Intervention.FormationChange change -> describeShiftsOfFormationChange(change);
        };
    }

    String acceptedLine(Intervention move, Deployment resultingDeployment) {
        String description = describe(move);
        return messages.text(DugoutText.ACCEPTED, description, resultingDeployment.label());
    }

    String refusedLine(RefusalReason reason) {
        String reasonText = messages.text(reason);
        return messages.text(DugoutText.REFUSED, reasonText);
    }

    String undoneLine() {
        return messages.text(DugoutText.UNDONE);
    }

    String proposalText(Deployment target, String shiftsText) {
        return messages.text(DugoutText.FORMATION_PROPOSAL, target.label(), shiftsText);
    }

    String outcomeLine(Intervention move, InterventionResult result) {
        String description = describe(move);
        return switch (result) {
            case InterventionResult.Executed executed -> messages.text(DugoutText.OUTCOME_EXECUTED, description);
            case InterventionResult.Pending pending -> messages.text(DugoutText.OUTCOME_PENDING, description);
            case InterventionResult.Refused refused -> describeRefusedOutcome(description, refused);
        };
    }

    String describeShifts(List<SectorShift> shifts) {
        return shifts.stream()
                .map(this::describeShift)
                .collect(Collectors.joining(SHIFT_SEPARATOR));
    }

    private String describeRefusedOutcome(String description, InterventionResult.Refused refused) {
        String reasonText = messages.text(refused.reason());
        return messages.text(DugoutText.OUTCOME_REFUSED, description, reasonText);
    }

    private String describeStyle(Intervention.StyleChange change) {
        String styleText = messages.text(change.style());
        return messages.text(DugoutText.MOVE_STYLE, styleText);
    }

    private String describeSubstitution(Intervention.VoluntarySubstitution substitution) {
        String leaving = substitution.leaving().name();
        String entering = substitution.entering().name();
        return messages.text(DugoutText.MOVE_SUBSTITUTION, leaving, entering);
    }

    private String describeSectorMove(Intervention.SectorMove sectorMove) {
        SectorShift shift = new SectorShift(sectorMove.player(), sectorMove.sector());
        List<SectorShift> shifts = List.of(shift);
        String shiftsText = describeShifts(shifts);
        return messages.text(DugoutText.MOVE_SHIFTS, shiftsText);
    }

    private String describeShiftsOfFormationChange(Intervention.FormationChange change) {
        String shiftsText = describeShifts(change.shifts());
        return messages.text(DugoutText.MOVE_SHIFTS, shiftsText);
    }

    private String describeShift(SectorShift shift) {
        String sectorText = messages.text(shift.sector());
        return messages.text(DugoutText.SHIFT, shift.player().name(), sectorText);
    }
}
