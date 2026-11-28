package org.tasktelemetry.matchsimulator.cli.dugout;

import java.io.PrintStream;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import org.tasktelemetry.matchsimulator.coach.human.DugoutSession;
import org.tasktelemetry.matchsimulator.coach.human.PlannedMoves;
import org.tasktelemetry.matchsimulator.coach.human.SheetPlayer;
import org.tasktelemetry.matchsimulator.coach.human.TeamSheet;
import org.tasktelemetry.matchsimulator.dugout.DugoutDesk;
import org.tasktelemetry.matchsimulator.dugout.DugoutPresenter;
import org.tasktelemetry.matchsimulator.dugout.DugoutView;
import org.tasktelemetry.matchsimulator.dugout.FormationProposal;
import org.tasktelemetry.matchsimulator.dugout.MoveReply;
import org.tasktelemetry.matchsimulator.engine.event.Deployment;
import org.tasktelemetry.matchsimulator.engine.intervention.Intervention;
import org.tasktelemetry.matchsimulator.engine.intervention.InterventionResult;
import org.tasktelemetry.matchsimulator.message.UserMessages;

public final class ConsoleDugout implements DugoutSession {

    private final DugoutInput input;
    private final PrintStream out;
    private final DugoutCommandParser parser;
    private final DugoutScreen screen;
    private final DugoutPresenter presenter;
    private final Runnable chronicleAlignment;

    private ConsoleDugout(DugoutInput input, PrintStream out, DugoutCommandParser parser, DugoutScreen screen,
            DugoutPresenter presenter, Runnable chronicleAlignment) {
        this.input = input;
        this.out = out;
        this.parser = parser;
        this.screen = screen;
        this.presenter = presenter;
        this.chronicleAlignment = chronicleAlignment;
    }

    public static ConsoleDugout standard(DugoutInput input, PrintStream out, UserMessages messages,
            String coachName, Runnable chronicleAlignment) {
        Objects.requireNonNull(input, "input must not be null");
        Objects.requireNonNull(out, "output must not be null");
        Objects.requireNonNull(messages, "messages must not be null");
        Objects.requireNonNull(coachName, "coach name must not be null");
        Objects.requireNonNull(chronicleAlignment, "chronicle alignment must not be null");
        DugoutCommandParser parser = new DugoutCommandParser();
        DugoutScreen screen = new DugoutScreen(messages);
        DugoutPresenter presenter = new DugoutPresenter(messages, coachName);
        return new ConsoleDugout(input, out, parser, screen, presenter, chronicleAlignment);
    }

    @Override
    public boolean isPauseRequested() {
        return input.isPauseRequested();
    }

    @Override
    public void prepareForPause() {
        chronicleAlignment.run();
    }

    @Override
    public List<Intervention> open(TeamSheet sheet, PlannedMoves plannedMoves) {
        DugoutDesk desk = presenter.deskFor(sheet, plannedMoves);
        OpenDugout dugout = new OpenDugout(sheet, plannedMoves, desk);
        discardLinesWrittenBeforeTheOpening();
        showSheet(dugout);
        runCommandsUntilResumeOrEndOfInput(dugout);
        return desk.accepted();
    }

    @Override
    public void showOutcomes(List<Intervention> moves, List<InterventionResult> results) {
        List<String> lines = presenter.outcomeLines(moves, results);
        lines.forEach(out::println);
    }

    private void discardLinesWrittenBeforeTheOpening() {
        input.discardQueuedLines();
    }

    private void runCommandsUntilResumeOrEndOfInput(OpenDugout dugout) {
        Optional<DugoutCommand> command = readCommand();
        while (command.isPresent() && !isResume(command.get())) {
            runCommand(command.get(), dugout);
            command = readCommand();
        }
    }

    private boolean isResume(DugoutCommand command) {
        return command instanceof DugoutCommand.Resume;
    }

    private Optional<DugoutCommand> readCommand() {
        Optional<String> line = askForALine();
        while (line.isPresent()) {
            Optional<DugoutCommand> command = parseOrReportProblem(line.get());
            if (command.isPresent()) {
                return command;
            }
            line = askForALine();
        }
        return Optional.empty();
    }

    private Optional<String> askForALine() {
        String prompt = screen.promptLine();
        out.print(prompt);
        out.flush();
        Optional<String> line = input.awaitLine();
        if (line.isEmpty()) {
            out.println();
        }
        return line;
    }

    private Optional<DugoutCommand> parseOrReportProblem(String line) {
        try {
            DugoutCommand command = parser.parse(line);
            return Optional.of(command);
        } catch (InvalidDugoutCommandException problem) {
            reportProblem(problem);
            return Optional.empty();
        }
    }

    private void runCommand(DugoutCommand command, OpenDugout dugout) {
        try {
            execute(command, dugout);
        } catch (InvalidDugoutCommandException problem) {
            reportProblem(problem);
        }
    }

    private void execute(DugoutCommand command, OpenDugout dugout) {
        switch (command) {
            case DugoutCommand.Substitute substitute -> programSubstitution(substitute, dugout);
            case DugoutCommand.ChangeFormation change -> programFormation(change, dugout);
            case DugoutCommand.ChangeStyle change -> programStyle(change, dugout);
            case DugoutCommand.Undo undo -> undoMoves(dugout);
            case DugoutCommand.Help help -> showHelp();
            case DugoutCommand.Redraw redraw -> showSheet(dugout);
            case DugoutCommand.Resume resume -> {
            }
        }
    }

    private void programSubstitution(DugoutCommand.Substitute command, OpenDugout dugout) {
        requireInRoster(dugout.sheet(), command.leavingNumber());
        requireInRoster(dugout.sheet(), command.enteringNumber());
        MoveReply reply = dugout.desk().substitute(command.leavingNumber(), command.enteringNumber());
        showReply(reply);
    }

    private void programStyle(DugoutCommand.ChangeStyle command, OpenDugout dugout) {
        MoveReply reply = dugout.desk().changeStyle(command.style());
        showReply(reply);
    }

    private void programFormation(DugoutCommand.ChangeFormation command, OpenDugout dugout) {
        Deployment target = command.target();
        requireAnotherAvailableFormation(target, dugout.moves());
        FormationProposal proposal = dugout.desk().proposeFormation(target);
        Optional<DugoutAnswer> answer = askToConfirm(proposal);
        if (answer.isEmpty()) {
            return;
        }
        settleProposal(answer.get(), proposal, dugout.desk());
    }

    private void settleProposal(DugoutAnswer answer, FormationProposal proposal, DugoutDesk desk) {
        if (answer == DugoutAnswer.YES) {
            MoveReply reply = desk.confirm(proposal);
            showReply(reply);
            return;
        }
        String declined = screen.declinedLine();
        out.println(declined);
    }

    private Optional<DugoutAnswer> askToConfirm(FormationProposal proposal) {
        String proposalLine = screen.proposalLine(proposal);
        out.println(proposalLine);
        Optional<String> line = askForALine();
        while (line.isPresent()) {
            Optional<DugoutAnswer> answer = DugoutAnswer.of(line.get());
            if (answer.isPresent()) {
                return answer;
            }
            String confirmAgain = screen.confirmAgainLine();
            out.println(confirmAgain);
            line = askForALine();
        }
        return Optional.empty();
    }

    private void showReply(MoveReply reply) {
        String line = reply.text();
        out.println(line);
    }

    private void undoMoves(OpenDugout dugout) {
        MoveReply reply = dugout.desk().undo();
        showReply(reply);
    }

    private void showHelp() {
        List<String> lines = screen.helpLines();
        lines.forEach(out::println);
    }

    private void showSheet(OpenDugout dugout) {
        DugoutView view = dugout.desk().view();
        List<String> lines = screen.sheetLines(view);
        lines.forEach(out::println);
    }

    private void reportProblem(InvalidDugoutCommandException problem) {
        String line = screen.problemLine(problem);
        out.println(line);
    }

    private void requireInRoster(TeamSheet sheet, int number) {
        Optional<SheetPlayer> player = sheet.playerNumbered(number);
        if (player.isEmpty()) {
            throw numberNotInRoster(sheet, number);
        }
    }

    private InvalidDugoutCommandException numberNotInRoster(TeamSheet sheet, int number) {
        List<SheetPlayer> roster = sheet.players();
        return new InvalidDugoutCommandException(DugoutProblem.NUMBER_NOT_IN_ROSTER, number, roster.size());
    }

    private void requireAnotherAvailableFormation(Deployment target, PlannedMoves moves) {
        Deployment resulting = moves.resultingDeployment();
        List<Deployment> available = moves.availableFormations();
        boolean anotherIsAvailable = available.stream().anyMatch(formation -> !formation.equals(resulting));
        if (!anotherIsAvailable) {
            throw new InvalidDugoutCommandException(DugoutProblem.NO_OTHER_FORMATION_AVAILABLE);
        }
        if (!available.contains(target)) {
            throw formationNotAvailable(target, available);
        }
        if (target.equals(resulting)) {
            throw formationAlreadyInPlace(target);
        }
    }

    private InvalidDugoutCommandException formationAlreadyInPlace(Deployment target) {
        String targetLabel = target.label();
        return new InvalidDugoutCommandException(DugoutProblem.FORMATION_ALREADY_IN_PLACE, targetLabel);
    }

    private InvalidDugoutCommandException formationNotAvailable(Deployment target, List<Deployment> available) {
        String targetLabel = target.label();
        String availableLabels = screen.formationLabels(available);
        return new InvalidDugoutCommandException(DugoutProblem.FORMATION_NOT_AVAILABLE, targetLabel,
                availableLabels);
    }

    private record OpenDugout(TeamSheet sheet, PlannedMoves moves, DugoutDesk desk) {
    }
}
