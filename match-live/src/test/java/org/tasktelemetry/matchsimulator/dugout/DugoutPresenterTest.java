package org.tasktelemetry.matchsimulator.dugout;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.coach.config.Formation;
import org.tasktelemetry.matchsimulator.coach.config.FormationCatalog;
import org.tasktelemetry.matchsimulator.coach.human.PlannedMoves;
import org.tasktelemetry.matchsimulator.coach.human.TeamSheet;
import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.event.Deployment;
import org.tasktelemetry.matchsimulator.engine.event.FatigueBand;
import org.tasktelemetry.matchsimulator.engine.intervention.ChangeReason;
import org.tasktelemetry.matchsimulator.engine.intervention.Intervention;
import org.tasktelemetry.matchsimulator.engine.intervention.InterventionResult;
import org.tasktelemetry.matchsimulator.engine.intervention.RefusalReason;
import org.tasktelemetry.matchsimulator.engine.team.PlayStyle;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.message.UserMessages;

class DugoutPresenterTest {

    private final DugoutFixture fixture = new DugoutFixture();
    private final UserMessages messages = UserMessages.italian();
    private final DugoutPresenter presenter = new DugoutPresenter(messages, DugoutFixture.HOME_COACH);

    @Test
    void theHeaderCarriesTheMinuteAndTheScoreOfTheSheetAndTheAvailableFormations() {
        TeamSheet sheet = fixture.sheetAfter(fixture.kickOff(), fixture.awayGoal(63));
        PlannedMoves moves = fixture.plannedMoves(sheet, DugoutFixture.acceptEverything());

        DugoutView view = presenter.deskFor(sheet, moves).view();

        assertThat(view.header()).hasSize(3);
        assertThat(view.header().get(0))
                .isEqualTo("Panchina di Lilliput Dragons (all. Giorgio Parodi) - 63' - Lilliput Dragons 0-1 Utopia Titans");
        assertThat(view.header().get(1))
                .endsWith("modulo " + sheet.deployment().label() + ", cambi 0 di " + sheet.maximumSubstitutions());
        assertThat(view.header().get(2)).isEqualTo("Moduli disponibili: 5-3-2, 4-5-1, 4-4-2, 3-5-2, 4-3-3, 4-2-4, 2-3-5, 3-4-3, 5-4-1");
    }

    @Test
    void theItalianFactoryBuildsThePresenterWithTheItalianMessages() {
        TeamSheet sheet = fixture.sheetAtKickOff();
        PlannedMoves moves = fixture.plannedMoves(sheet, DugoutFixture.acceptEverything());

        DugoutView view = DugoutPresenter.italian(DugoutFixture.HOME_COACH).deskFor(sheet, moves).view();

        assertThat(view.header().get(0)).startsWith("Panchina di Lilliput Dragons (all. Giorgio Parodi) - 0'");
    }

    @Test
    void theSectionsAreOnPitchOnBenchAndUnavailableInThatOrderAndAnEmptyOneIsMissing() {
        Player leaving = fixture.starter(Role.MIDFIELDER, 1);
        Player entering = fixture.benchPlayer(Role.MIDFIELDER, 0);
        TeamSheet atKickOff = fixture.sheetAtKickOff();
        TeamSheet afterSubstitution = fixture.sheetAfter(fixture.kickOff(), fixture.substitution(leaving, entering, 50));

        DugoutView kickOffView = viewOf(atKickOff);
        DugoutView substitutionView = viewOf(afterSubstitution);

        assertThat(kickOffView.sections()).extracting(RosterSection::kind)
                .containsExactly(RosterKind.ON_PITCH, RosterKind.ON_BENCH);
        assertThat(substitutionView.sections()).extracting(RosterSection::kind)
                .containsExactly(RosterKind.ON_PITCH, RosterKind.ON_BENCH, RosterKind.UNAVAILABLE);
        assertThat(substitutionView.sections()).extracting(RosterSection::title)
                .containsExactly("In campo", "In panchina", "Non più disponibili");
    }

    @Test
    void theRowsFollowTheRosterOrderWithNumbersFixedFromOne() {
        TeamSheet sheet = fixture.sheetAtKickOff();

        DugoutView view = viewOf(sheet);

        List<RosterRow> rows = view.sections().stream().flatMap(section -> section.rows().stream()).toList();
        assertThat(rows).extracting(RosterRow::number)
                .containsExactlyElementsOf(sheet.players().stream().map(player -> player.number()).toList());
        assertThat(rows.get(0).number()).isEqualTo(1);
        assertThat(rows).extracting(RosterRow::name)
                .containsExactlyElementsOf(sheet.players().stream().map(player -> player.player().name()).toList());
    }

    @Test
    void aRowOnThePitchCarriesPositionRoleFatigueAndCaution() {
        Player tiredDefender = fixture.starter(Role.DEFENDER, 0);
        Player exhaustedForward = fixture.starter(Role.FORWARD, 0);
        Player cautionedMidfielder = fixture.starter(Role.MIDFIELDER, 0);
        TeamSheet sheet = fixture.sheetAfter(fixture.kickOff(), fixture.tired(tiredDefender, FatigueBand.TIRED, 20),
                fixture.tired(exhaustedForward, FatigueBand.EXHAUSTED, 30),
                fixture.yellowCard(cautionedMidfielder, 35));

        DugoutView view = viewOf(sheet);

        RosterRow tired = rowOf(view, fixture.numberOf(sheet, tiredDefender));
        assertThat(tired.position()).isEqualTo("in difesa (difensore)");
        assertThat(tired.role()).isEqualTo("difensore");
        assertThat(tired.fatigue()).isEqualTo("stanco");
        assertThat(tired.caution()).isEmpty();
        assertThat(tired.unavailableReason()).isEmpty();
        RosterRow exhausted = rowOf(view, fixture.numberOf(sheet, exhaustedForward));
        assertThat(exhausted.fatigue()).isEqualTo("sfinito");
        RosterRow cautioned = rowOf(view, fixture.numberOf(sheet, cautionedMidfielder));
        assertThat(cautioned.position()).isEqualTo("a centrocampo (centrocampista)");
        assertThat(cautioned.caution()).isEqualTo("ammonito");
    }

    @Test
    void aPlayerOutOfPositionKeepsHisBaseRoleAndIsFlaggedOutOfPosition() {
        Player defenderPlayingUpFront = fixture.starter(Role.DEFENDER, 0);
        Player defenderInPlace = fixture.starter(Role.DEFENDER, 1);
        TeamSheet sheet = fixture.sheetAfter(fixture.kickOff(),
                fixture.moved(defenderPlayingUpFront, Role.FORWARD, 40));

        DugoutView view = viewOf(sheet);

        RosterRow movedRow = rowOf(view, fixture.numberOf(sheet, defenderPlayingUpFront));
        assertThat(movedRow.position()).isEqualTo("in attacco (difensore)");
        assertThat(movedRow.role()).isEqualTo("difensore");
        assertThat(movedRow.outOfPosition()).isTrue();
        assertThat(rowOf(view, fixture.numberOf(sheet, defenderInPlace)).outOfPosition()).isFalse();
    }

    @Test
    void onlyThePlayersOnThePitchCanBeFlaggedOutOfPosition() {
        TeamSheet sheet = fixture.sheetAtKickOff();

        DugoutView view = viewOf(sheet);

        RosterSection bench = view.sections().stream()
                .filter(section -> section.kind() == RosterKind.ON_BENCH)
                .findFirst()
                .orElseThrow();
        assertThat(bench.rows()).extracting(RosterRow::outOfPosition).containsOnly(false);
    }

    @Test
    void everyRowShowsTheStartingLetterOfItsPlayerAndTheBenchShowsR() {
        Player goalkeeper = fixture.starter(Role.GOALKEEPER, 0);
        Player defender = fixture.starter(Role.DEFENDER, 0);
        Player midfielder = fixture.starter(Role.MIDFIELDER, 0);
        Player forward = fixture.starter(Role.FORWARD, 0);
        Player reserve = fixture.benchPlayer(Role.FORWARD, 0);
        TeamSheet sheet = fixture.sheetAfter(fixture.kickOff(), fixture.moved(defender, Role.FORWARD, 40));

        DugoutView view = viewOf(sheet);

        assertThat(rowOf(view, fixture.numberOf(sheet, goalkeeper)).letter()).isEqualTo("P");
        assertThat(rowOf(view, fixture.numberOf(sheet, defender)).letter()).isEqualTo("D");
        assertThat(rowOf(view, fixture.numberOf(sheet, midfielder)).letter()).isEqualTo("C");
        assertThat(rowOf(view, fixture.numberOf(sheet, forward)).letter()).isEqualTo("A");
        assertThat(rowOf(view, fixture.numberOf(sheet, reserve)).letter()).isEqualTo("R");
    }

    @Test
    void theLetterIsDisabledForTheInjuredAndTheSentOffAndEnabledForTheOthersEvenTheSubstituted() {
        Player injured = fixture.starter(Role.DEFENDER, 0);
        Player sentOff = fixture.starter(Role.FORWARD, 0);
        Player substituted = fixture.starter(Role.MIDFIELDER, 1);
        Player entering = fixture.benchPlayer(Role.MIDFIELDER, 0);
        Player waiting = fixture.benchPlayer(Role.FORWARD, 0);
        Player playing = fixture.starter(Role.MIDFIELDER, 0);
        TeamSheet sheet = fixture.sheetAfter(fixture.kickOff(), fixture.injury(injured, 10),
                fixture.redCard(sentOff, 20), fixture.substitution(substituted, entering, 50));

        DugoutView view = viewOf(sheet);

        assertThat(rowOf(view, fixture.numberOf(sheet, injured)).letterEnabled()).isFalse();
        assertThat(rowOf(view, fixture.numberOf(sheet, sentOff)).letterEnabled()).isFalse();
        assertThat(rowOf(view, fixture.numberOf(sheet, substituted)).letterEnabled()).isTrue();
        assertThat(rowOf(view, fixture.numberOf(sheet, waiting)).letterEnabled()).isTrue();
        assertThat(rowOf(view, fixture.numberOf(sheet, playing)).letterEnabled()).isTrue();
        assertThat(rowOf(view, fixture.numberOf(sheet, injured)).letter()).isEqualTo("D");
    }

    @Test
    void aRowOnTheBenchHasOnlyTheRoleAndARowOfWhoLeftHasTheReason() {
        Player leaving = fixture.starter(Role.MIDFIELDER, 1);
        Player entering = fixture.benchPlayer(Role.MIDFIELDER, 0);
        Player waiting = fixture.benchPlayer(Role.FORWARD, 0);
        TeamSheet sheet = fixture.sheetAfter(fixture.kickOff(), fixture.substitution(leaving, entering, 50));

        DugoutView view = viewOf(sheet);

        RosterRow onTheBench = rowOf(view, fixture.numberOf(sheet, waiting));
        assertThat(onTheBench.role()).isEqualTo("attaccante");
        assertThat(onTheBench.position()).isEmpty();
        assertThat(onTheBench.fatigue()).isEmpty();
        assertThat(onTheBench.caution()).isEmpty();
        assertThat(onTheBench.unavailableReason()).isEmpty();
        RosterRow whoLeft = rowOf(view, fixture.numberOf(sheet, leaving));
        assertThat(whoLeft.unavailableReason()).isEqualTo("sostituito");
        assertThat(whoLeft.role()).isEqualTo("centrocampista");
        assertThat(whoLeft.position()).isEmpty();
        assertThat(whoLeft.fatigue()).isEmpty();
        RosterRow whoEntered = rowOf(view, fixture.numberOf(sheet, entering));
        assertThat(whoEntered.position()).isEqualTo("a centrocampo (centrocampista)");
        assertThat(whoEntered.fatigue()).isEqualTo("fresco");
    }

    @Test
    void everyRowCarriesTheStarsOfThePlayerComputedOnHisNaturalRole() {
        Player defender = fixture.starter(Role.DEFENDER, 0);
        TeamSheet sheet = fixture.sheetAtKickOff();
        int expectedStars = new StarRater().starsOf(defender);

        RosterRow row = rowOf(viewOf(sheet), fixture.numberOf(sheet, defender));

        assertThat(row.stars()).isEqualTo(expectedStars);
        assertThat(row.stars()).isBetween(1, StarRater.MAX_STARS);
    }

    @Test
    void aPresenterWithAWindowedRaterShowsTheStarsOfThatWindow() {
        StarRater windowRater = new StarRater(new StarScale(1, 5));
        DugoutPresenter windowPresenter = new DugoutPresenter(messages, DugoutFixture.HOME_COACH, windowRater);
        Player defender = fixture.starter(Role.DEFENDER, 0);
        TeamSheet sheet = fixture.sheetAtKickOff();
        PlannedMoves moves = fixture.plannedMoves(sheet, DugoutFixture.acceptEverything());
        int expectedStars = windowRater.starsOf(defender);

        DugoutView view = windowPresenter.deskFor(sheet, moves).view();

        RosterRow row = rowOf(view, fixture.numberOf(sheet, defender));
        assertThat(row.stars()).isEqualTo(expectedStars);
        assertThat(expectedStars).isNotEqualTo(new StarRater().starsOf(defender));
    }

    @Test
    void aPresenterWithoutARaterKeepsTheOneToHundredScale() {
        Player defender = fixture.starter(Role.DEFENDER, 0);
        TeamSheet sheet = fixture.sheetAtKickOff();
        PlannedMoves moves = fixture.plannedMoves(sheet, DugoutFixture.acceptEverything());
        int expectedStars = new StarRater(StarScale.fullRange()).starsOf(defender);

        DugoutView view = DugoutPresenter.italian(DugoutFixture.HOME_COACH).deskFor(sheet, moves).view();

        assertThat(rowOf(view, fixture.numberOf(sheet, defender)).stars()).isEqualTo(expectedStars);
    }

    @Test
    void aNullRaterIsRejected() {
        assertThatThrownBy(() -> new DugoutPresenter(messages, DugoutFixture.HOME_COACH, null))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void theFormationChoicesAreTheAvailableOnesExceptTheResultingOneInTheSameOrder() {
        TeamSheet sheet = fixture.sheetAtKickOff();
        PlannedMoves moves = fixture.plannedMoves(sheet, DugoutFixture.acceptEverything());
        Deployment resulting = moves.resultingDeployment();

        DugoutView view = presenter.deskFor(sheet, moves).view();

        List<Deployment> expected = moves.availableFormations().stream()
                .filter(formation -> !formation.equals(resulting))
                .toList();
        assertThat(view.formationChoices()).extracting(FormationChoice::formation).containsExactlyElementsOf(expected);
        assertThat(view.formationChoices()).extracting(FormationChoice::label)
                .containsExactlyElementsOf(expected.stream().map(Deployment::label).toList());
    }

    @Test
    void withoutAFormationDifferentFromTheCurrentOneThereAreNoFormationChoices() {
        TeamSheet sheet = fixture.sheetAtKickOff();
        Deployment current = sheet.deployment();
        Formation currentFormation = new Formation(current.defenders(), current.midfielders(), current.forwards(), 0);
        FormationCatalog onlyTheCurrent = new FormationCatalog(List.of(currentFormation));
        PlannedMoves moves = fixture.plannedMoves(sheet, onlyTheCurrent, DugoutFixture.acceptEverything());

        DugoutView view = presenter.deskFor(sheet, moves).view();

        assertThat(view.formationChoices()).isEmpty();
        assertThat(view.header().get(2)).isEqualTo("Moduli disponibili: " + current.label());
    }

    @Test
    void theSixStylesAreOfferedWithTheirWord() {
        TeamSheet sheet = fixture.sheetAtKickOff();

        DugoutView view = viewOf(sheet);

        assertThat(view.styleChoices()).extracting(StyleChoice::style).containsExactly(PlayStyle.values());
        assertThat(view.styleChoices()).extracting(StyleChoice::label)
                .containsExactly(messages.text(PlayStyle.BALANCED), messages.text(PlayStyle.ATTACKING),
                        messages.text(PlayStyle.DEFENSIVE), messages.text(PlayStyle.POSSESSION),
                        messages.text(PlayStyle.COUNTER_ATTACK), messages.text(PlayStyle.PRECAUTION));
    }

    @Test
    void theChoicesAndThePlannedMovesAreRecalculatedAfterEveryMove() {
        TeamSheet sheet = fixture.sheetAtKickOff();
        PlannedMoves moves = fixture.plannedMoves(sheet, DugoutFixture.acceptEverything());
        DugoutDesk desk = presenter.deskFor(sheet, moves);
        Deployment current = sheet.deployment();
        Deployment target = desk.view().formationChoices().get(0).formation();
        assertThat(desk.view().plannedMoves()).containsExactly("Mosse accettate: nessuna");

        desk.confirm(desk.proposeFormation(target));

        DugoutView after = desk.view();
        assertThat(after.formationChoices()).extracting(FormationChoice::formation)
                .contains(current).doesNotContain(target);
        assertThat(after.plannedMoves()).hasSize(3);
        assertThat(after.plannedMoves().get(0)).isEqualTo("Mosse accettate:");
        assertThat(after.plannedMoves().get(1)).startsWith("1. spostamenti: ");
        assertThat(after.plannedMoves().get(2))
                .isEqualTo("Dopo le mosse: gioco " + messages.text(sheet.style()) + ", modulo " + target.label());
    }

    @Test
    void afterAConfirmedFormationChangeTheRowsShowTheNewPositionsAndTheOutOfPositionMarks() {
        TeamSheet sheet = fixture.sheetAtKickOff();
        PlannedMoves moves = fixture.plannedMoves(sheet, DugoutFixture.acceptEverything());
        DugoutDesk desk = presenter.deskFor(sheet, moves);
        Deployment target = desk.view().formationChoices().get(0).formation();
        long outOfPositionBefore = outOfPositionCount(desk.view());

        desk.confirm(desk.proposeFormation(target));

        DugoutView after = desk.view();
        assertThat(playersAt(after, messages.text(Role.FORWARD))).isEqualTo(target.forwards());
        assertThat(playersAt(after, messages.text(Role.DEFENDER))).isEqualTo(target.defenders());
        assertThat(playersAt(after, messages.text(Role.MIDFIELDER))).isEqualTo(target.midfielders());
        assertThat(outOfPositionBefore).isZero();
        assertThat(outOfPositionCount(after)).isPositive();
    }

    @Test
    void aPlannedSubstitutionMovesTheEnteringPlayerOnThePitchAndTheLeavingOneAmongTheUnavailable() {
        Player leaving = fixture.starter(Role.MIDFIELDER, 1);
        Player entering = fixture.benchPlayer(Role.MIDFIELDER, 0);
        TeamSheet sheet = fixture.sheetAtKickOff();
        PlannedMoves moves = fixture.plannedMoves(sheet, DugoutFixture.acceptEverything());
        DugoutDesk desk = presenter.deskFor(sheet, moves);

        desk.substitute(fixture.numberOf(sheet, leaving), fixture.numberOf(sheet, entering));

        DugoutView after = desk.view();
        assertThat(rowOf(after, fixture.numberOf(sheet, leaving)).unavailableReason()).isEqualTo("sostituito");
        assertThat(rowOf(after, fixture.numberOf(sheet, entering)).position())
                .isEqualTo("a centrocampo (centrocampista)");
    }

    @Test
    void aPlayerPlannedToEnterAndThenToLeaveEndsAmongTheUnavailableAndTheSecondEnteringOneIsOnThePitch() {
        Player first = fixture.starter(Role.MIDFIELDER, 1);
        Player second = fixture.benchPlayer(Role.MIDFIELDER, 0);
        Player third = fixture.benchPlayer(Role.MIDFIELDER, 1);
        TeamSheet sheet = fixture.sheetAtKickOff();
        PlannedMoves moves = fixture.plannedMoves(sheet, DugoutFixture.acceptEverything());
        DugoutDesk desk = presenter.deskFor(sheet, moves);

        desk.substitute(fixture.numberOf(sheet, first), fixture.numberOf(sheet, second));
        desk.substitute(fixture.numberOf(sheet, second), fixture.numberOf(sheet, third));

        DugoutView after = desk.view();
        assertThat(rowOf(after, fixture.numberOf(sheet, first)).unavailableReason()).isEqualTo("sostituito");
        assertThat(rowOf(after, fixture.numberOf(sheet, second)).unavailableReason()).isEqualTo("sostituito");
        assertThat(rowOf(after, fixture.numberOf(sheet, third)).position())
                .isEqualTo("a centrocampo (centrocampista)");
        assertThat(after.sections()).extracting(RosterSection::kind)
                .contains(RosterKind.ON_PITCH, RosterKind.UNAVAILABLE);
    }

    private long playersAt(DugoutView view, String sectorText) {
        return view.sections().stream()
                .filter(section -> section.kind() == RosterKind.ON_PITCH)
                .flatMap(section -> section.rows().stream())
                .filter(row -> row.position().startsWith(sectorText))
                .count();
    }

    private long outOfPositionCount(DugoutView view) {
        return view.sections().stream()
                .flatMap(section -> section.rows().stream())
                .filter(RosterRow::outOfPosition)
                .count();
    }

    @Test
    void theOutcomeLinesHaveOneLinePerMoveWithTheExecutedRefusedOrPendingWording() {
        Player leaving = fixture.starter(Role.DEFENDER, 0);
        Player entering = fixture.benchPlayer(Role.DEFENDER, 0);
        Intervention substitution = new Intervention.VoluntarySubstitution(MatchSide.HOME, leaving, entering,
                ChangeReason.MANAGER_DECISION);
        Intervention style = new Intervention.StyleChange(MatchSide.HOME, PlayStyle.ATTACKING,
                ChangeReason.MANAGER_DECISION);
        Intervention styleAgain = new Intervention.StyleChange(MatchSide.HOME, PlayStyle.DEFENSIVE,
                ChangeReason.MANAGER_DECISION);

        List<String> lines = presenter.outcomeLines(List.of(substitution, style, styleAgain),
                List.of(InterventionResult.executed(), InterventionResult.refused(RefusalReason.MATCH_NOT_IN_PLAY),
                        InterventionResult.pending()));

        assertThat(lines).containsExactly("Eseguito: cambio, fuori " + leaving.name() + " e dentro " + entering.name(),
                "Rifiutato: gioco offensivo (la partita non è in corso)", "In attesa: gioco difensivo");
    }

    @Test
    void movesAndResultsOfDifferentLengthAreRejected() {
        Intervention style = new Intervention.StyleChange(MatchSide.HOME, PlayStyle.ATTACKING,
                ChangeReason.MANAGER_DECISION);

        assertThatThrownBy(() -> presenter.outcomeLines(List.of(style), List.of()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private DugoutView viewOf(TeamSheet sheet) {
        PlannedMoves moves = fixture.plannedMoves(sheet, DugoutFixture.acceptEverything());
        return presenter.deskFor(sheet, moves).view();
    }

    private RosterRow rowOf(DugoutView view, int number) {
        return view.sections().stream()
                .flatMap(section -> section.rows().stream())
                .filter(row -> row.number() == number)
                .findFirst()
                .orElseThrow();
    }
}
