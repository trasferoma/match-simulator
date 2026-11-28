package org.tasktelemetry.matchsimulator.dugout;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.coach.human.PlannedMoves;
import org.tasktelemetry.matchsimulator.coach.human.TeamSheet;
import org.tasktelemetry.matchsimulator.engine.event.Deployment;
import org.tasktelemetry.matchsimulator.engine.intervention.Intervention;
import org.tasktelemetry.matchsimulator.engine.intervention.RefusalReason;
import org.tasktelemetry.matchsimulator.engine.team.PlayStyle;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.Role;

class DugoutDeskTest {

    private final DugoutFixture fixture = new DugoutFixture();
    private final DugoutPresenter presenter = DugoutPresenter.italian(DugoutFixture.HOME_COACH);

    @Test
    void aSubstitutionIsAcceptedWithTheNamesOfThePlayersAndTheResultingFormation() {
        TeamSheet sheet = fixture.sheetAtKickOff();
        DugoutDesk desk = deskWhereEverythingIsAccepted(sheet);
        Player leaving = fixture.starter(Role.DEFENDER, 0);
        Player entering = fixture.benchPlayer(Role.DEFENDER, 0);

        MoveReply reply = desk.substitute(fixture.numberOf(sheet, leaving), fixture.numberOf(sheet, entering));

        assertThat(reply.accepted()).isTrue();
        assertThat(reply.text()).isEqualTo("Accettato: cambio, fuori " + leaving.name() + " e dentro "
                + entering.name() + " (modulo " + sheet.deployment().label() + ")");
        assertThat(desk.accepted()).hasSize(1);
        assertThat(desk.accepted().get(0)).isInstanceOf(Intervention.VoluntarySubstitution.class);
    }

    @Test
    void aNumberOutsideTheRosterIsRejected() {
        TeamSheet sheet = fixture.sheetAtKickOff();
        DugoutDesk desk = deskWhereEverythingIsAccepted(sheet);
        int rosterSize = sheet.players().size();

        assertThatThrownBy(() -> desk.substitute(0, 12)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> desk.substitute(3, rosterSize + 1)).isInstanceOf(IllegalArgumentException.class);
        assertThat(desk.accepted()).isEmpty();
    }

    @Test
    void aSubstitutionRefusedByTheEngineIsRepliedWithItsReasonAndIsNotProgrammed() {
        TeamSheet sheet = fixture.sheetAtKickOff();
        Player goalkeeper = fixture.starter(Role.GOALKEEPER, 0);
        Player midfielder = fixture.benchPlayer(Role.MIDFIELDER, 0);
        PlannedMoves moves = fixture.plannedMoves(sheet, DugoutFixture.refusing(
                move -> move instanceof Intervention.VoluntarySubstitution substitution
                        && substitution.leaving().equals(goalkeeper),
                RefusalReason.GOALKEEPER_NOT_COVERED));
        DugoutDesk desk = presenter.deskFor(sheet, moves);

        MoveReply reply = desk.substitute(fixture.numberOf(sheet, goalkeeper), fixture.numberOf(sheet, midfielder));

        assertThat(reply.accepted()).isFalse();
        assertThat(reply.text())
                .isEqualTo("Rifiutato: in porta non ci sarebbe esattamente un portiere (non programmato)");
        assertThat(desk.accepted()).isEmpty();
    }

    @Test
    void aStyleIsAcceptedOrRefusedWithItsText() {
        TeamSheet sheet = fixture.sheetAtKickOff();
        DugoutDesk accepting = deskWhereEverythingIsAccepted(sheet);
        PlannedMoves refusingMoves = fixture.plannedMoves(sheet, DugoutFixture.refusing(
                move -> move instanceof Intervention.StyleChange, RefusalReason.STYLE_ALREADY_IN_USE));
        DugoutDesk refusing = presenter.deskFor(sheet, refusingMoves);

        MoveReply accepted = accepting.changeStyle(PlayStyle.ATTACKING);
        MoveReply refused = refusing.changeStyle(PlayStyle.ATTACKING);

        assertThat(accepted.accepted()).isTrue();
        assertThat(accepted.text()).isEqualTo("Accettato: gioco offensivo (modulo " + sheet.deployment().label() + ")");
        assertThat(refused.accepted()).isFalse();
        assertThat(refused.text()).isEqualTo("Rifiutato: la squadra gioca già con quello stile (non programmato)");
        assertThat(refusing.accepted()).isEmpty();
    }

    @Test
    void aFormationProposalIsMadeWithoutAcceptingIt() {
        TeamSheet sheet = fixture.sheetAtKickOff();
        DugoutDesk desk = deskWhereEverythingIsAccepted(sheet);
        Deployment target = desk.view().formationChoices().get(0).formation();

        FormationProposal proposal = desk.proposeFormation(target);

        assertThat(proposal.target()).isEqualTo(target);
        assertThat(proposal.change().shifts()).isNotEmpty();
        assertThat(proposal.shiftsText()).isNotBlank();
        assertThat(proposal.text()).isEqualTo("Proposta per il modulo " + target.label() + ": "
                + proposal.shiftsText() + ".");
        assertThat(desk.accepted()).isEmpty();
    }

    @Test
    void aProposalIsMadeOnlyForAFormationAmongTheOfferedOnes() {
        TeamSheet sheet = fixture.sheetAtKickOff();
        DugoutDesk desk = deskWhereEverythingIsAccepted(sheet);
        Deployment current = sheet.deployment();
        Deployment notAvailable = new Deployment(6, 2, 2);

        assertThatThrownBy(() -> desk.proposeFormation(current)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> desk.proposeFormation(notAvailable)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void confirmingAProposalAcceptsTheFormationChangeWithTheResultingFormation() {
        TeamSheet sheet = fixture.sheetAtKickOff();
        DugoutDesk desk = deskWhereEverythingIsAccepted(sheet);
        Deployment target = desk.view().formationChoices().get(0).formation();
        FormationProposal proposal = desk.proposeFormation(target);

        MoveReply reply = desk.confirm(proposal);

        assertThat(reply.accepted()).isTrue();
        assertThat(reply.text()).isEqualTo("Accettato: spostamenti: " + proposal.shiftsText() + " (modulo "
                + target.label() + ")");
        assertThat(desk.accepted()).containsExactly(proposal.change());
    }

    @Test
    void aProposalConfirmedAfterOtherMovesIsStillEvaluatedByThePreview() {
        TeamSheet sheet = fixture.sheetAtKickOff();
        PlannedMoves moves = fixture.plannedMoves(sheet, DugoutFixture.refusing(
                move -> move instanceof Intervention.FormationChange, RefusalReason.MATCH_NOT_IN_PLAY));
        DugoutDesk desk = presenter.deskFor(sheet, moves);
        Deployment target = desk.view().formationChoices().get(0).formation();
        FormationProposal proposal = desk.proposeFormation(target);
        desk.changeStyle(PlayStyle.DEFENSIVE);

        MoveReply reply = desk.confirm(proposal);

        assertThat(reply.accepted()).isFalse();
        assertThat(reply.text()).isEqualTo("Rifiutato: la partita non è in corso (non programmato)");
        assertThat(desk.accepted()).hasSize(1);
    }

    @Test
    void undoRemovesTheAcceptedMovesAndRepliesThatTheyWereUndone() {
        TeamSheet sheet = fixture.sheetAtKickOff();
        DugoutDesk desk = deskWhereEverythingIsAccepted(sheet);
        desk.changeStyle(PlayStyle.ATTACKING);

        MoveReply reply = desk.undo();

        assertThat(reply).isEqualTo(new MoveReply(true, "Mosse annullate."));
        assertThat(desk.accepted()).isEmpty();
        assertThat(desk.view().plannedMoves()).isEqualTo(List.of("Mosse accettate: nessuna"));
    }

    @Test
    void theAcceptedMovesComeInTheOrderOfAcceptance() {
        TeamSheet sheet = fixture.sheetAtKickOff();
        DugoutDesk desk = deskWhereEverythingIsAccepted(sheet);
        Player leaving = fixture.starter(Role.DEFENDER, 0);
        Player entering = fixture.benchPlayer(Role.DEFENDER, 0);

        desk.changeStyle(PlayStyle.ATTACKING);
        desk.substitute(fixture.numberOf(sheet, leaving), fixture.numberOf(sheet, entering));

        assertThat(desk.accepted()).hasSize(2);
        assertThat(desk.accepted().get(0)).isInstanceOf(Intervention.StyleChange.class);
        assertThat(desk.accepted().get(1)).isInstanceOf(Intervention.VoluntarySubstitution.class);
    }

    private DugoutDesk deskWhereEverythingIsAccepted(TeamSheet sheet) {
        PlannedMoves moves = fixture.plannedMoves(sheet, DugoutFixture.acceptEverything());
        return presenter.deskFor(sheet, moves);
    }
}
