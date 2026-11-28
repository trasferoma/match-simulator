package org.tasktelemetry.matchsimulator.dugout;

import java.util.List;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.coach.human.PlannedMoves;
import org.tasktelemetry.matchsimulator.coach.human.SheetPlayer;
import org.tasktelemetry.matchsimulator.coach.human.TeamSheet;
import org.tasktelemetry.matchsimulator.engine.event.Deployment;
import org.tasktelemetry.matchsimulator.engine.intervention.Intervention;
import org.tasktelemetry.matchsimulator.engine.intervention.PreviewVerdict;
import org.tasktelemetry.matchsimulator.engine.team.PlayStyle;

public final class DugoutDesk {

    private final TeamSheet sheet;
    private final PlannedMoves moves;
    private final DugoutPresenter presenter;
    private final MoveWording wording;

    DugoutDesk(TeamSheet sheet, PlannedMoves moves, DugoutPresenter presenter, MoveWording wording) {
        this.sheet = sheet;
        this.moves = moves;
        this.presenter = presenter;
        this.wording = wording;
    }

    public DugoutView view() {
        return presenter.viewOf(sheet, moves);
    }

    public MoveReply substitute(int leavingNumber, int enteringNumber) {
        SheetPlayer leaving = findInRoster(leavingNumber);
        SheetPlayer entering = findInRoster(enteringNumber);
        Intervention substitution = moves.substitution(leaving.player(), entering.player());
        return submit(substitution);
    }

    public FormationProposal proposeFormation(Deployment target) {
        Objects.requireNonNull(target, "target formation must not be null");
        requireOffered(target);
        Intervention.FormationChange change = moves.formationChange(target);
        String shiftsText = wording.describeShifts(change.shifts());
        String text = wording.proposalText(target, shiftsText);
        return new FormationProposal(target, change, shiftsText, text);
    }

    public MoveReply confirm(FormationProposal proposal) {
        Objects.requireNonNull(proposal, "proposal must not be null");
        return submit(proposal.change());
    }

    public MoveReply changeStyle(PlayStyle style) {
        Intervention styleChange = moves.styleChange(style);
        return submit(styleChange);
    }

    public MoveReply undo() {
        moves.clear();
        String undone = wording.undoneLine();
        return new MoveReply(true, undone);
    }

    public List<Intervention> accepted() {
        return moves.accepted();
    }

    private MoveReply submit(Intervention move) {
        PreviewVerdict verdict = moves.submit(move);
        return switch (verdict) {
            case PreviewVerdict.Accepted accepted -> describeAccepted(move);
            case PreviewVerdict.Refused refused -> describeRefused(refused);
        };
    }

    private MoveReply describeAccepted(Intervention move) {
        Deployment resultingDeployment = moves.resultingDeployment();
        String line = wording.acceptedLine(move, resultingDeployment);
        return new MoveReply(true, line);
    }

    private MoveReply describeRefused(PreviewVerdict.Refused refused) {
        String line = wording.refusedLine(refused.reason());
        return new MoveReply(false, line);
    }

    private SheetPlayer findInRoster(int number) {
        return sheet.playerNumbered(number)
                .orElseThrow(() -> new IllegalArgumentException("number " + number + " is not in the roster"));
    }

    private void requireOffered(Deployment target) {
        List<FormationChoice> offered = presenter.offerFormations(moves);
        boolean isOffered = offered.stream().anyMatch(choice -> choice.formation().equals(target));
        if (!isOffered) {
            throw new IllegalArgumentException("formation " + target.label() + " is not among the offered ones");
        }
    }
}
