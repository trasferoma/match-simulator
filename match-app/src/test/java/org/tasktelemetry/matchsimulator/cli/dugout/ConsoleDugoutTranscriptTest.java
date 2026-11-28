package org.tasktelemetry.matchsimulator.cli.dugout;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.coach.MatchMoment.InterventionPreview;
import org.tasktelemetry.matchsimulator.coach.config.Formation;
import org.tasktelemetry.matchsimulator.coach.config.FormationCatalog;
import org.tasktelemetry.matchsimulator.coach.human.PlannedMoves;
import org.tasktelemetry.matchsimulator.coach.human.TeamSheet;
import org.tasktelemetry.matchsimulator.dugout.DugoutFixture;
import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.event.Deployment;
import org.tasktelemetry.matchsimulator.engine.event.FatigueBand;
import org.tasktelemetry.matchsimulator.engine.intervention.ChangeReason;
import org.tasktelemetry.matchsimulator.engine.intervention.Intervention;
import org.tasktelemetry.matchsimulator.engine.intervention.InterventionResult;
import org.tasktelemetry.matchsimulator.engine.intervention.PreviewVerdict;
import org.tasktelemetry.matchsimulator.engine.intervention.RefusalReason;
import org.tasktelemetry.matchsimulator.engine.team.PlayStyle;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.message.UserMessages;

class ConsoleDugoutTranscriptTest {

    private final DugoutFixture fixture = new DugoutFixture();
    private final UserMessages messages = UserMessages.italian();

    @Test
    void theFullSheetListsEverySectionWithFatigueCautionAndOutOfPositionMarks() {
        assertThat(fullSheetSession()).isEqualTo(expected(FULL_SHEET_SESSION));
    }

    @Test
    void theSheetAtKickOffEndsWithoutMovesWhenTheInputEnds() {
        assertThat(emptySessionAtKickOff()).isEqualTo(expected(EMPTY_SESSION_AT_KICK_OFF));
    }

    @Test
    void aSubstitutionAndAStyleAreAcceptedAndABlankLineRedrawsTheSheetWithTheMoves() {
        assertThat(acceptedMovesSession()).isEqualTo(expected(ACCEPTED_MOVES_SESSION));
    }

    @Test
    void movesRefusedByTheEngineAreShownWithTheirReason() {
        assertThat(refusedMovesSession()).isEqualTo(expected(REFUSED_MOVES_SESSION));
    }

    @Test
    void aFormationProposalIsConfirmedAndEntersTheMoves() {
        assertThat(formationConfirmedSession()).isEqualTo(expected(FORMATION_CONFIRMED_SESSION));
    }

    @Test
    void aFormationProposalIsDeclinedAfterAnUnclearAnswerAndLeavesNoMove() {
        assertThat(formationDeclinedSession()).isEqualTo(expected(FORMATION_DECLINED_SESSION));
    }

    @Test
    void aFormationProposalPendingWhenTheInputEndsKeepsOnlyTheEarlierMoves() {
        assertThat(formationPendingAtTheEndOfTheInputSession()).isEqualTo(expected(FORMATION_PENDING_SESSION));
    }

    @Test
    void undoRemovesTheAcceptedMoves() {
        assertThat(undoSession()).isEqualTo(expected(UNDO_SESSION));
    }

    @Test
    void helpListsTheCommands() {
        assertThat(helpSession()).isEqualTo(expected(HELP_SESSION));
    }

    @Test
    void everyReadingProblemIsReportedAndTheSessionGoesOn() {
        assertThat(readingProblemsSession()).isEqualTo(expected(READING_PROBLEMS_SESSION));
    }

    @Test
    void whenNoOtherFormationIsAvailableTheSheetSaysSo() {
        assertThat(noOtherFormationSession()).isEqualTo(expected(NO_OTHER_FORMATION_SESSION));
    }

    @Test
    void theOutcomesAfterTheResumeAreExecutedRefusedOrPending() {
        assertThat(outcomesSession()).isEqualTo(expected(OUTCOMES_SESSION));
    }

    String fullSheetSession() {
        Player tiredDefender = fixture.starter(Role.DEFENDER, 0);
        Player defenderUpFront = fixture.starter(Role.DEFENDER, 1);
        Player exhaustedForward = fixture.starter(Role.FORWARD, 0);
        Player cautionedMidfielder = fixture.starter(Role.MIDFIELDER, 0);
        Player leaving = fixture.starter(Role.MIDFIELDER, 1);
        Player entering = fixture.benchPlayer(Role.MIDFIELDER, 0);
        TeamSheet sheet = fixture.sheetAfter(fixture.kickOff(), fixture.tired(tiredDefender, FatigueBand.TIRED, 20),
                fixture.tired(exhaustedForward, FatigueBand.EXHAUSTED, 30),
                fixture.yellowCard(cautionedMidfielder, 35), fixture.moved(defenderUpFront, Role.FORWARD, 40),
                fixture.substitution(leaving, entering, 50), fixture.awayGoal(63));
        PlannedMoves moves = fixture.plannedMoves(sheet, DugoutFixture.acceptEverything());
        return runOpen(sheet, moves);
    }

    String emptySessionAtKickOff() {
        TeamSheet sheet = fixture.sheetAtKickOff();
        PlannedMoves moves = fixture.plannedMoves(sheet, DugoutFixture.acceptEverything());
        return runOpen(sheet, moves);
    }

    String acceptedMovesSession() {
        TeamSheet sheet = fixture.sheetAtKickOff();
        PlannedMoves moves = fixture.plannedMoves(sheet, DugoutFixture.acceptEverything());
        Player leaving = fixture.starter(Role.DEFENDER, 0);
        Player entering = fixture.benchPlayer(Role.DEFENDER, 0);
        String substitution = "cambio " + fixture.numberOf(sheet, leaving) + " " + fixture.numberOf(sheet, entering);
        return runOpen(sheet, moves, substitution, "stile offensivo", "", "riprendi");
    }

    String refusedMovesSession() {
        TeamSheet sheet = fixture.sheetAtKickOff();
        Player goalkeeper = fixture.starter(Role.GOALKEEPER, 0);
        Player midfielder = fixture.benchPlayer(Role.MIDFIELDER, 0);
        PlannedMoves moves = fixture.plannedMoves(sheet, refusingGoalkeeperChangesAndStyles(goalkeeper));
        String substitution = "cambio " + fixture.numberOf(sheet, goalkeeper) + " "
                + fixture.numberOf(sheet, midfielder);
        return runOpen(sheet, moves, substitution, "stile possesso", "riprendi");
    }

    String formationConfirmedSession() {
        TeamSheet sheet = fixture.sheetAtKickOff();
        PlannedMoves moves = fixture.plannedMoves(sheet, DugoutFixture.acceptEverything());
        Deployment target = anotherFormation(moves, sheet);
        return runOpen(sheet, moves, "modulo " + target.label(), "s", "", "riprendi");
    }

    String formationDeclinedSession() {
        TeamSheet sheet = fixture.sheetAtKickOff();
        PlannedMoves moves = fixture.plannedMoves(sheet, DugoutFixture.acceptEverything());
        Deployment target = anotherFormation(moves, sheet);
        return runOpen(sheet, moves, "modulo " + target.label(), "forse", "n", "riprendi");
    }

    String formationPendingAtTheEndOfTheInputSession() {
        TeamSheet sheet = fixture.sheetAtKickOff();
        PlannedMoves moves = fixture.plannedMoves(sheet, DugoutFixture.acceptEverything());
        Deployment target = anotherFormation(moves, sheet);
        Player leaving = fixture.starter(Role.DEFENDER, 0);
        Player entering = fixture.benchPlayer(Role.DEFENDER, 0);
        String substitution = "cambio " + fixture.numberOf(sheet, leaving) + " " + fixture.numberOf(sheet, entering);
        return runOpen(sheet, moves, substitution, "modulo " + target.label());
    }

    String undoSession() {
        TeamSheet sheet = fixture.sheetAtKickOff();
        PlannedMoves moves = fixture.plannedMoves(sheet, DugoutFixture.acceptEverything());
        return runOpen(sheet, moves, "stile contropiede", "annulla", "", "riprendi");
    }

    String helpSession() {
        TeamSheet sheet = fixture.sheetAtKickOff();
        PlannedMoves moves = fixture.plannedMoves(sheet, DugoutFixture.acceptEverything());
        return runOpen(sheet, moves, "aiuto", "riprendi");
    }

    String readingProblemsSession() {
        TeamSheet sheet = fixture.sheetAtKickOff();
        PlannedMoves moves = fixture.plannedMoves(sheet, DugoutFixture.acceptEverything());
        String current = sheet.deployment().label();
        return runOpen(sheet, moves, "vai", "cambio 3", "riprendi adesso", "cambio uno 12", "cambio 0 12",
                "cambio 3 99", "stile folle", "modulo quattro", "modulo 6-2-2", "modulo " + current, "riprendi");
    }

    String noOtherFormationSession() {
        TeamSheet sheet = fixture.sheetAtKickOff();
        Deployment current = sheet.deployment();
        Formation currentFormation = new Formation(current.defenders(), current.midfielders(), current.forwards(), 0);
        FormationCatalog onlyTheCurrent = new FormationCatalog(List.of(currentFormation));
        PlannedMoves moves = fixture.plannedMoves(sheet, onlyTheCurrent, DugoutFixture.acceptEverything());
        return runOpen(sheet, moves, "modulo " + current.label(), "riprendi");
    }

    String outcomesSession() {
        Player leaving = fixture.starter(Role.DEFENDER, 0);
        Player entering = fixture.benchPlayer(Role.DEFENDER, 0);
        Intervention substitution = new Intervention.VoluntarySubstitution(MatchSide.HOME, leaving, entering,
                ChangeReason.MANAGER_DECISION);
        Intervention style = new Intervention.StyleChange(MatchSide.HOME, PlayStyle.ATTACKING,
                ChangeReason.MANAGER_DECISION);
        Intervention styleAgain = new Intervention.StyleChange(MatchSide.HOME, PlayStyle.DEFENSIVE,
                ChangeReason.MANAGER_DECISION);
        List<Intervention> moves = List.of(substitution, style, styleAgain);
        List<InterventionResult> results = List.of(InterventionResult.executed(),
                InterventionResult.refused(RefusalReason.MATCH_NOT_IN_PLAY), InterventionResult.pending());
        ByteArrayOutputStream captured = new ByteArrayOutputStream();
        ConsoleDugout dugout = consoleOver(new ScriptedAnswers(), captured);
        dugout.showOutcomes(moves, results);
        return captured.toString(StandardCharsets.UTF_8);
    }

    private String runOpen(TeamSheet sheet, PlannedMoves moves, String... answers) {
        ByteArrayOutputStream captured = new ByteArrayOutputStream();
        ConsoleDugout dugout = consoleOver(new ScriptedAnswers(answers), captured);
        dugout.open(sheet, moves);
        return captured.toString(StandardCharsets.UTF_8);
    }

    private ConsoleDugout consoleOver(ScriptedAnswers input, ByteArrayOutputStream captured) {
        PrintStream out = new PrintStream(captured, true, StandardCharsets.UTF_8);
        return ConsoleDugout.standard(input, out, messages, DugoutFixture.HOME_COACH, () -> { });
    }

    private InterventionPreview refusingGoalkeeperChangesAndStyles(Player goalkeeper) {
        return requests -> requests.stream()
                .map(request -> verdictOf(request, goalkeeper))
                .toList();
    }

    private PreviewVerdict verdictOf(Intervention request, Player goalkeeper) {
        return switch (request) {
            case Intervention.StyleChange change -> PreviewVerdict.refused(RefusalReason.STYLE_ALREADY_IN_USE);
            case Intervention.VoluntarySubstitution substitution when substitution.leaving().equals(goalkeeper) ->
                    PreviewVerdict.refused(RefusalReason.GOALKEEPER_NOT_COVERED);
            default -> PreviewVerdict.accepted();
        };
    }

    private Deployment anotherFormation(PlannedMoves moves, TeamSheet sheet) {
        Deployment current = sheet.deployment();
        return moves.availableFormations().stream()
                .filter(formation -> !formation.equals(current))
                .findFirst()
                .orElseThrow();
    }

    private String expected(String text) {
        return text.replace("\n", System.lineSeparator());
    }

    private static final class ScriptedAnswers implements DugoutInput {

        private final Deque<String> lines = new ArrayDeque<>();

        ScriptedAnswers(String... answers) {
            lines.addAll(List.of(answers));
        }

        @Override
        public boolean isPauseRequested() {
            return false;
        }

        @Override
        public void discardQueuedLines() {
        }

        @Override
        public Optional<String> awaitLine() {
            return Optional.ofNullable(lines.pollFirst());
        }
    }

    private static final String KICK_OFF_SHEET_TOP = """
            Panchina di Atletico Mare (all. Giorgio Parodi) - 0' - Atletico Mare 0-0 Sporting Collina
            Gioco offensivo, modulo 4-3-3, cambi 0 di 5
            Moduli disponibili: 5-3-2, 4-5-1, 4-4-2, 3-5-2, 4-3-3
            In campo
             1 Marco Bianchi      in porta (portiere)             PAS  58 DRI  55 TIR  52 CON  55 POS  78 VEL  56 AER  69 POR  84 RES  60  fresco
             2 Luca Ferri         in difesa (difensore)           PAS  63 DRI  58 TIR  50 CON  75 POS  76 VEL  65 AER  76 POR  32 RES  58  fresco
             3 Paolo Greco        in difesa (difensore)           PAS  64 DRI  54 TIR  51 CON  76 POS  77 VEL  66 AER  72 POR  33 RES  52  fresco
             4 Davide Serra       in difesa (difensore)           PAS  62 DRI  57 TIR  54 CON  74 POS  75 VEL  64 AER  75 POR  36 RES  70  fresco
             5 Fabio Longo        a centrocampo (centrocampista)  PAS  77 DRI  72 TIR  62 CON  67 POS  68 VEL  67 AER  62 POR  30 RES  74  fresco
             6 Matteo Gallo       a centrocampo (centrocampista)  PAS  78 DRI  68 TIR  63 CON  68 POS  69 VEL  68 AER  58 POR  31 RES  68  fresco
             7 Simone Fontana     in attacco (attaccante)         PAS  66 DRI  77 TIR  80 CON  42 POS  65 VEL  74 AER  71 POR  34 RES  48  fresco
             8 Enrico Pellegrini  in difesa (difensore)           PAS  64 DRI  54 TIR  51 CON  76 POS  77 VEL  66 AER  72 POR  33 RES  45  fresco
             9 Tommaso Vitale     a centrocampo (centrocampista)  PAS  76 DRI  71 TIR  66 CON  66 POS  67 VEL  66 AER  61 POR  34 RES  79  fresco
            10 Daniele Costa      in attacco (attaccante)         PAS  67 DRI  78 TIR  76 CON  43 POS  66 VEL  75 AER  72 POR  30 RES  40  fresco
            11 Emanuele Sala      in attacco (attaccante)         PAS  65 DRI  76 TIR  79 CON  46 POS  64 VEL  73 AER  70 POR  33 RES  31  fresco
            In panchina
            12 Andrea Conti       difensore       PAS  61 DRI  56 TIR  53 CON  78 POS  74 VEL  63 AER  74 POR  35 RES  66
            13 Stefano Moretti    centrocampista  PAS  74 DRI  69 TIR  64 CON  69 POS  70 VEL  64 AER  59 POR  32 RES  82
            14 Nicola Rinaldi     centrocampista  PAS  75 DRI  70 TIR  65 CON  70 POS  66 VEL  65 AER  60 POR  33 RES  88
            15 Roberto Villa      attaccante      PAS  64 DRI  75 TIR  78 CON  45 POS  68 VEL  72 AER  69 POR  32 RES  33
            16 Giorgio Neri       portiere        PAS  61 DRI  58 TIR  50 CON  53 POS  76 VEL  59 AER  72 POR  82 RES  55
            17 Claudio Riva       difensore       PAS  61 DRI  56 TIR  53 CON  78 POS  74 VEL  63 AER  74 POR  35 RES  62
            18 Alessio Marini     centrocampista  PAS  74 DRI  69 TIR  64 CON  69 POS  70 VEL  64 AER  59 POR  32 RES  85
            """;

    private static final String FULL_SHEET_SESSION = """
            Panchina di Atletico Mare (all. Giorgio Parodi) - 63' - Atletico Mare 0-1 Sporting Collina
            Gioco offensivo, modulo 3-3-4, cambi 1 di 5
            Moduli disponibili: 5-3-2, 4-5-1, 4-4-2, 3-5-2, 4-3-3
            In campo
             1 Marco Bianchi      in porta (portiere)                  PAS  58 DRI  55 TIR  52 CON  55 POS  78 VEL  56 AER  69 POR  84 RES  60  fresco
             2 Luca Ferri         in difesa (difensore)                PAS  63 DRI  58 TIR  50 CON  75 POS  76 VEL  65 AER  76 POR  32 RES  58  stanco
             3 Paolo Greco        in attacco (difensore, fuori ruolo)  PAS  64 DRI  54 TIR  51 CON  76 POS  77 VEL  66 AER  72 POR  33 RES  52  fresco
             4 Davide Serra       in difesa (difensore)                PAS  62 DRI  57 TIR  54 CON  74 POS  75 VEL  64 AER  75 POR  36 RES  70  fresco
             5 Fabio Longo        a centrocampo (centrocampista)       PAS  77 DRI  72 TIR  62 CON  67 POS  68 VEL  67 AER  62 POR  30 RES  74  fresco  ammonito
             7 Simone Fontana     in attacco (attaccante)              PAS  66 DRI  77 TIR  80 CON  42 POS  65 VEL  74 AER  71 POR  34 RES  48  sfinito
             8 Enrico Pellegrini  in difesa (difensore)                PAS  64 DRI  54 TIR  51 CON  76 POS  77 VEL  66 AER  72 POR  33 RES  45  fresco
             9 Tommaso Vitale     a centrocampo (centrocampista)       PAS  76 DRI  71 TIR  66 CON  66 POS  67 VEL  66 AER  61 POR  34 RES  79  fresco
            10 Daniele Costa      in attacco (attaccante)              PAS  67 DRI  78 TIR  76 CON  43 POS  66 VEL  75 AER  72 POR  30 RES  40  fresco
            11 Emanuele Sala      in attacco (attaccante)              PAS  65 DRI  76 TIR  79 CON  46 POS  64 VEL  73 AER  70 POR  33 RES  31  fresco
            13 Stefano Moretti    a centrocampo (centrocampista)       PAS  74 DRI  69 TIR  64 CON  69 POS  70 VEL  64 AER  59 POR  32 RES  82  fresco
            In panchina
            12 Andrea Conti       difensore       PAS  61 DRI  56 TIR  53 CON  78 POS  74 VEL  63 AER  74 POR  35 RES  66
            14 Nicola Rinaldi     centrocampista  PAS  75 DRI  70 TIR  65 CON  70 POS  66 VEL  65 AER  60 POR  33 RES  88
            15 Roberto Villa      attaccante      PAS  64 DRI  75 TIR  78 CON  45 POS  68 VEL  72 AER  69 POR  32 RES  33
            16 Giorgio Neri       portiere        PAS  61 DRI  58 TIR  50 CON  53 POS  76 VEL  59 AER  72 POR  82 RES  55
            17 Claudio Riva       difensore       PAS  61 DRI  56 TIR  53 CON  78 POS  74 VEL  63 AER  74 POR  35 RES  62
            18 Alessio Marini     centrocampista  PAS  74 DRI  69 TIR  64 CON  69 POS  70 VEL  64 AER  59 POR  32 RES  85
            Non più disponibili
             6 Matteo Gallo       sostituito
            Mosse accettate: nessuna
            >\s
            """;

    private static final String EMPTY_SESSION_AT_KICK_OFF = KICK_OFF_SHEET_TOP + """
            Mosse accettate: nessuna
            >\s
            """;

    private static final String ACCEPTED_MOVES_SESSION = KICK_OFF_SHEET_TOP + """
            Mosse accettate: nessuna
            > Accettato: cambio, fuori Luca Ferri e dentro Andrea Conti (modulo 4-3-3)
            > Accettato: gioco offensivo (modulo 4-3-3)
            > Panchina di Atletico Mare (all. Giorgio Parodi) - 0' - Atletico Mare 0-0 Sporting Collina
            Gioco offensivo, modulo 4-3-3, cambi 0 di 5
            Moduli disponibili: 5-3-2, 4-5-1, 4-4-2, 3-5-2, 4-3-3
            In campo
             1 Marco Bianchi      in porta (portiere)             PAS  58 DRI  55 TIR  52 CON  55 POS  78 VEL  56 AER  69 POR  84 RES  60  fresco
             2 Luca Ferri         in difesa (difensore)           PAS  63 DRI  58 TIR  50 CON  75 POS  76 VEL  65 AER  76 POR  32 RES  58  fresco
             3 Paolo Greco        in difesa (difensore)           PAS  64 DRI  54 TIR  51 CON  76 POS  77 VEL  66 AER  72 POR  33 RES  52  fresco
             4 Davide Serra       in difesa (difensore)           PAS  62 DRI  57 TIR  54 CON  74 POS  75 VEL  64 AER  75 POR  36 RES  70  fresco
             5 Fabio Longo        a centrocampo (centrocampista)  PAS  77 DRI  72 TIR  62 CON  67 POS  68 VEL  67 AER  62 POR  30 RES  74  fresco
             6 Matteo Gallo       a centrocampo (centrocampista)  PAS  78 DRI  68 TIR  63 CON  68 POS  69 VEL  68 AER  58 POR  31 RES  68  fresco
             7 Simone Fontana     in attacco (attaccante)         PAS  66 DRI  77 TIR  80 CON  42 POS  65 VEL  74 AER  71 POR  34 RES  48  fresco
             8 Enrico Pellegrini  in difesa (difensore)           PAS  64 DRI  54 TIR  51 CON  76 POS  77 VEL  66 AER  72 POR  33 RES  45  fresco
             9 Tommaso Vitale     a centrocampo (centrocampista)  PAS  76 DRI  71 TIR  66 CON  66 POS  67 VEL  66 AER  61 POR  34 RES  79  fresco
            10 Daniele Costa      in attacco (attaccante)         PAS  67 DRI  78 TIR  76 CON  43 POS  66 VEL  75 AER  72 POR  30 RES  40  fresco
            11 Emanuele Sala      in attacco (attaccante)         PAS  65 DRI  76 TIR  79 CON  46 POS  64 VEL  73 AER  70 POR  33 RES  31  fresco
            In panchina
            12 Andrea Conti       difensore       PAS  61 DRI  56 TIR  53 CON  78 POS  74 VEL  63 AER  74 POR  35 RES  66
            13 Stefano Moretti    centrocampista  PAS  74 DRI  69 TIR  64 CON  69 POS  70 VEL  64 AER  59 POR  32 RES  82
            14 Nicola Rinaldi     centrocampista  PAS  75 DRI  70 TIR  65 CON  70 POS  66 VEL  65 AER  60 POR  33 RES  88
            15 Roberto Villa      attaccante      PAS  64 DRI  75 TIR  78 CON  45 POS  68 VEL  72 AER  69 POR  32 RES  33
            16 Giorgio Neri       portiere        PAS  61 DRI  58 TIR  50 CON  53 POS  76 VEL  59 AER  72 POR  82 RES  55
            17 Claudio Riva       difensore       PAS  61 DRI  56 TIR  53 CON  78 POS  74 VEL  63 AER  74 POR  35 RES  62
            18 Alessio Marini     centrocampista  PAS  74 DRI  69 TIR  64 CON  69 POS  70 VEL  64 AER  59 POR  32 RES  85
            Mosse accettate:
            1. cambio, fuori Luca Ferri e dentro Andrea Conti
            2. gioco offensivo
            Dopo le mosse: gioco offensivo, modulo 4-3-3
            >\s""";

    private static final String REFUSED_MOVES_SESSION = KICK_OFF_SHEET_TOP + """
            Mosse accettate: nessuna
            > Rifiutato: in porta non ci sarebbe esattamente un portiere (non programmato)
            > Rifiutato: la squadra gioca già con quello stile (non programmato)
            >\s""";

    private static final String FORMATION_CONFIRMED_SESSION = KICK_OFF_SHEET_TOP + """
            Mosse accettate: nessuna
            > Proposta per il modulo 5-3-2: Daniele Costa in difesa. Confermi? (s/n)
            > Accettato: spostamenti: Daniele Costa in difesa (modulo 5-3-2)
            > Panchina di Atletico Mare (all. Giorgio Parodi) - 0' - Atletico Mare 0-0 Sporting Collina
            Gioco offensivo, modulo 4-3-3, cambi 0 di 5
            Moduli disponibili: 5-3-2, 4-5-1, 4-4-2, 3-5-2, 4-3-3
            In campo
             1 Marco Bianchi      in porta (portiere)             PAS  58 DRI  55 TIR  52 CON  55 POS  78 VEL  56 AER  69 POR  84 RES  60  fresco
             2 Luca Ferri         in difesa (difensore)           PAS  63 DRI  58 TIR  50 CON  75 POS  76 VEL  65 AER  76 POR  32 RES  58  fresco
             3 Paolo Greco        in difesa (difensore)           PAS  64 DRI  54 TIR  51 CON  76 POS  77 VEL  66 AER  72 POR  33 RES  52  fresco
             4 Davide Serra       in difesa (difensore)           PAS  62 DRI  57 TIR  54 CON  74 POS  75 VEL  64 AER  75 POR  36 RES  70  fresco
             5 Fabio Longo        a centrocampo (centrocampista)  PAS  77 DRI  72 TIR  62 CON  67 POS  68 VEL  67 AER  62 POR  30 RES  74  fresco
             6 Matteo Gallo       a centrocampo (centrocampista)  PAS  78 DRI  68 TIR  63 CON  68 POS  69 VEL  68 AER  58 POR  31 RES  68  fresco
             7 Simone Fontana     in attacco (attaccante)         PAS  66 DRI  77 TIR  80 CON  42 POS  65 VEL  74 AER  71 POR  34 RES  48  fresco
             8 Enrico Pellegrini  in difesa (difensore)           PAS  64 DRI  54 TIR  51 CON  76 POS  77 VEL  66 AER  72 POR  33 RES  45  fresco
             9 Tommaso Vitale     a centrocampo (centrocampista)  PAS  76 DRI  71 TIR  66 CON  66 POS  67 VEL  66 AER  61 POR  34 RES  79  fresco
            10 Daniele Costa      in attacco (attaccante)         PAS  67 DRI  78 TIR  76 CON  43 POS  66 VEL  75 AER  72 POR  30 RES  40  fresco
            11 Emanuele Sala      in attacco (attaccante)         PAS  65 DRI  76 TIR  79 CON  46 POS  64 VEL  73 AER  70 POR  33 RES  31  fresco
            In panchina
            12 Andrea Conti       difensore       PAS  61 DRI  56 TIR  53 CON  78 POS  74 VEL  63 AER  74 POR  35 RES  66
            13 Stefano Moretti    centrocampista  PAS  74 DRI  69 TIR  64 CON  69 POS  70 VEL  64 AER  59 POR  32 RES  82
            14 Nicola Rinaldi     centrocampista  PAS  75 DRI  70 TIR  65 CON  70 POS  66 VEL  65 AER  60 POR  33 RES  88
            15 Roberto Villa      attaccante      PAS  64 DRI  75 TIR  78 CON  45 POS  68 VEL  72 AER  69 POR  32 RES  33
            16 Giorgio Neri       portiere        PAS  61 DRI  58 TIR  50 CON  53 POS  76 VEL  59 AER  72 POR  82 RES  55
            17 Claudio Riva       difensore       PAS  61 DRI  56 TIR  53 CON  78 POS  74 VEL  63 AER  74 POR  35 RES  62
            18 Alessio Marini     centrocampista  PAS  74 DRI  69 TIR  64 CON  69 POS  70 VEL  64 AER  59 POR  32 RES  85
            Mosse accettate:
            1. spostamenti: Daniele Costa in difesa
            Dopo le mosse: gioco offensivo, modulo 5-3-2
            >\s""";

    private static final String FORMATION_DECLINED_SESSION = KICK_OFF_SHEET_TOP + """
            Mosse accettate: nessuna
            > Proposta per il modulo 5-3-2: Daniele Costa in difesa. Confermi? (s/n)
            > Rispondi s per confermare oppure n per rinunciare.
            > Proposta annullata.
            >\s""";

    private static final String FORMATION_PENDING_SESSION = KICK_OFF_SHEET_TOP + """
            Mosse accettate: nessuna
            > Accettato: cambio, fuori Luca Ferri e dentro Andrea Conti (modulo 4-3-3)
            > Proposta per il modulo 5-3-2: Daniele Costa in difesa. Confermi? (s/n)
            >\s
            >\s
            """;

    private static final String UNDO_SESSION = KICK_OFF_SHEET_TOP + """
            Mosse accettate: nessuna
            > Accettato: gioco di contropiede (modulo 4-3-3)
            > Mosse annullate.
            > Panchina di Atletico Mare (all. Giorgio Parodi) - 0' - Atletico Mare 0-0 Sporting Collina
            Gioco offensivo, modulo 4-3-3, cambi 0 di 5
            Moduli disponibili: 5-3-2, 4-5-1, 4-4-2, 3-5-2, 4-3-3
            In campo
             1 Marco Bianchi      in porta (portiere)             PAS  58 DRI  55 TIR  52 CON  55 POS  78 VEL  56 AER  69 POR  84 RES  60  fresco
             2 Luca Ferri         in difesa (difensore)           PAS  63 DRI  58 TIR  50 CON  75 POS  76 VEL  65 AER  76 POR  32 RES  58  fresco
             3 Paolo Greco        in difesa (difensore)           PAS  64 DRI  54 TIR  51 CON  76 POS  77 VEL  66 AER  72 POR  33 RES  52  fresco
             4 Davide Serra       in difesa (difensore)           PAS  62 DRI  57 TIR  54 CON  74 POS  75 VEL  64 AER  75 POR  36 RES  70  fresco
             5 Fabio Longo        a centrocampo (centrocampista)  PAS  77 DRI  72 TIR  62 CON  67 POS  68 VEL  67 AER  62 POR  30 RES  74  fresco
             6 Matteo Gallo       a centrocampo (centrocampista)  PAS  78 DRI  68 TIR  63 CON  68 POS  69 VEL  68 AER  58 POR  31 RES  68  fresco
             7 Simone Fontana     in attacco (attaccante)         PAS  66 DRI  77 TIR  80 CON  42 POS  65 VEL  74 AER  71 POR  34 RES  48  fresco
             8 Enrico Pellegrini  in difesa (difensore)           PAS  64 DRI  54 TIR  51 CON  76 POS  77 VEL  66 AER  72 POR  33 RES  45  fresco
             9 Tommaso Vitale     a centrocampo (centrocampista)  PAS  76 DRI  71 TIR  66 CON  66 POS  67 VEL  66 AER  61 POR  34 RES  79  fresco
            10 Daniele Costa      in attacco (attaccante)         PAS  67 DRI  78 TIR  76 CON  43 POS  66 VEL  75 AER  72 POR  30 RES  40  fresco
            11 Emanuele Sala      in attacco (attaccante)         PAS  65 DRI  76 TIR  79 CON  46 POS  64 VEL  73 AER  70 POR  33 RES  31  fresco
            In panchina
            12 Andrea Conti       difensore       PAS  61 DRI  56 TIR  53 CON  78 POS  74 VEL  63 AER  74 POR  35 RES  66
            13 Stefano Moretti    centrocampista  PAS  74 DRI  69 TIR  64 CON  69 POS  70 VEL  64 AER  59 POR  32 RES  82
            14 Nicola Rinaldi     centrocampista  PAS  75 DRI  70 TIR  65 CON  70 POS  66 VEL  65 AER  60 POR  33 RES  88
            15 Roberto Villa      attaccante      PAS  64 DRI  75 TIR  78 CON  45 POS  68 VEL  72 AER  69 POR  32 RES  33
            16 Giorgio Neri       portiere        PAS  61 DRI  58 TIR  50 CON  53 POS  76 VEL  59 AER  72 POR  82 RES  55
            17 Claudio Riva       difensore       PAS  61 DRI  56 TIR  53 CON  78 POS  74 VEL  63 AER  74 POR  35 RES  62
            18 Alessio Marini     centrocampista  PAS  74 DRI  69 TIR  64 CON  69 POS  70 VEL  64 AER  59 POR  32 RES  85
            Mosse accettate: nessuna
            >\s""";

    private static final String HELP_SESSION = KICK_OFF_SHEET_TOP + """
            Mosse accettate: nessuna
            > Comandi:
            cambio <esce> <entra>  sostituzione, con i numeri della rosa (esempio: cambio 7 14)
            modulo <D-C-A>  cambio di modulo fra quelli disponibili (esempio: modulo 4-3-3), poi si conferma
            stile <stile>  cambio di stile: offensivo, difensivo, equilibrato, possesso, contropiede
            annulla  toglie tutte le mosse accettate
            aiuto  mostra questo elenco
            (riga vuota)  mostra di nuovo la schermata
            riprendi  chiude la schermata e riprende la partita con le mosse accettate
            >\s""";

    private static final String READING_PROBLEMS_SESSION = KICK_OFF_SHEET_TOP + """
            Mosse accettate: nessuna
            > comando sconosciuto "vai": scrivi aiuto per l'elenco dei comandi
            > gli argomenti del comando cambio non sono quelli attesi: scrivi aiuto per l'elenco dei comandi
            > gli argomenti del comando riprendi non sono quelli attesi: scrivi aiuto per l'elenco dei comandi
            > "uno" non è un numero
            > il numero 0 non appartiene alla rosa (da 1 a 18)
            > il numero 99 non appartiene alla rosa (da 1 a 18)
            > stile sconosciuto "folle", stili ammessi: offensivo, difensivo, equilibrato, possesso, contropiede
            > "quattro" non è un modulo nella forma 4-4-2
            > il modulo 6-2-2 non è fra quelli disponibili: 5-3-2, 4-5-1, 4-4-2, 3-5-2, 4-3-3
            > il modulo 4-3-3 è già quello in campo
            >\s""";

    private static final String NO_OTHER_FORMATION_SESSION = """
            Panchina di Atletico Mare (all. Giorgio Parodi) - 0' - Atletico Mare 0-0 Sporting Collina
            Gioco offensivo, modulo 4-3-3, cambi 0 di 5
            Moduli disponibili: 4-3-3
            In campo
             1 Marco Bianchi      in porta (portiere)             PAS  58 DRI  55 TIR  52 CON  55 POS  78 VEL  56 AER  69 POR  84 RES  60  fresco
             2 Luca Ferri         in difesa (difensore)           PAS  63 DRI  58 TIR  50 CON  75 POS  76 VEL  65 AER  76 POR  32 RES  58  fresco
             3 Paolo Greco        in difesa (difensore)           PAS  64 DRI  54 TIR  51 CON  76 POS  77 VEL  66 AER  72 POR  33 RES  52  fresco
             4 Davide Serra       in difesa (difensore)           PAS  62 DRI  57 TIR  54 CON  74 POS  75 VEL  64 AER  75 POR  36 RES  70  fresco
             5 Fabio Longo        a centrocampo (centrocampista)  PAS  77 DRI  72 TIR  62 CON  67 POS  68 VEL  67 AER  62 POR  30 RES  74  fresco
             6 Matteo Gallo       a centrocampo (centrocampista)  PAS  78 DRI  68 TIR  63 CON  68 POS  69 VEL  68 AER  58 POR  31 RES  68  fresco
             7 Simone Fontana     in attacco (attaccante)         PAS  66 DRI  77 TIR  80 CON  42 POS  65 VEL  74 AER  71 POR  34 RES  48  fresco
             8 Enrico Pellegrini  in difesa (difensore)           PAS  64 DRI  54 TIR  51 CON  76 POS  77 VEL  66 AER  72 POR  33 RES  45  fresco
             9 Tommaso Vitale     a centrocampo (centrocampista)  PAS  76 DRI  71 TIR  66 CON  66 POS  67 VEL  66 AER  61 POR  34 RES  79  fresco
            10 Daniele Costa      in attacco (attaccante)         PAS  67 DRI  78 TIR  76 CON  43 POS  66 VEL  75 AER  72 POR  30 RES  40  fresco
            11 Emanuele Sala      in attacco (attaccante)         PAS  65 DRI  76 TIR  79 CON  46 POS  64 VEL  73 AER  70 POR  33 RES  31  fresco
            In panchina
            12 Andrea Conti       difensore       PAS  61 DRI  56 TIR  53 CON  78 POS  74 VEL  63 AER  74 POR  35 RES  66
            13 Stefano Moretti    centrocampista  PAS  74 DRI  69 TIR  64 CON  69 POS  70 VEL  64 AER  59 POR  32 RES  82
            14 Nicola Rinaldi     centrocampista  PAS  75 DRI  70 TIR  65 CON  70 POS  66 VEL  65 AER  60 POR  33 RES  88
            15 Roberto Villa      attaccante      PAS  64 DRI  75 TIR  78 CON  45 POS  68 VEL  72 AER  69 POR  32 RES  33
            16 Giorgio Neri       portiere        PAS  61 DRI  58 TIR  50 CON  53 POS  76 VEL  59 AER  72 POR  82 RES  55
            17 Claudio Riva       difensore       PAS  61 DRI  56 TIR  53 CON  78 POS  74 VEL  63 AER  74 POR  35 RES  62
            18 Alessio Marini     centrocampista  PAS  74 DRI  69 TIR  64 CON  69 POS  70 VEL  64 AER  59 POR  32 RES  85
            Mosse accettate: nessuna
            > non c'è un modulo diverso da quello in campo fra i disponibili
            >\s""";

    private static final String OUTCOMES_SESSION = """
            Eseguito: cambio, fuori Luca Ferri e dentro Andrea Conti
            Rifiutato: gioco offensivo (la partita non è in corso)
            In attesa: gioco difensivo
            """;
}
