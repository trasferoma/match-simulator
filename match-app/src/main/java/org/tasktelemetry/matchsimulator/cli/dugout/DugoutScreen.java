package org.tasktelemetry.matchsimulator.cli.dugout;

import java.util.List;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.tasktelemetry.matchsimulator.dugout.DugoutView;
import org.tasktelemetry.matchsimulator.dugout.FormationProposal;
import org.tasktelemetry.matchsimulator.dugout.RosterKind;
import org.tasktelemetry.matchsimulator.dugout.RosterRow;
import org.tasktelemetry.matchsimulator.dugout.RosterSection;
import org.tasktelemetry.matchsimulator.dugout.StarRater;
import org.tasktelemetry.matchsimulator.engine.event.Deployment;
import org.tasktelemetry.matchsimulator.message.UserMessages;

final class DugoutScreen {

    private static final int NUMBER_WIDTH = 2;
    private static final String FILLED_STAR = "*";
    private static final String EMPTY_STAR = "-";
    private static final String OUT_OF_POSITION_MARK = "!";
    private static final String SPACE = " ";
    private static final String LIST_SEPARATOR = ", ";

    private final UserMessages messages;

    DugoutScreen(UserMessages messages) {
        this.messages = messages;
    }

    List<String> sheetLines(DugoutView view) {
        List<RosterSection> sections = view.sections();
        RosterWidths widths = measureRoster(sections);
        List<String> rosterLines = sections.stream()
                .flatMap(section -> describeSection(section, widths).stream())
                .toList();
        return Stream.of(view.header(), rosterLines, view.plannedMoves())
                .flatMap(List::stream)
                .toList();
    }

    List<String> helpLines() {
        String title = messages.text(DugoutLabel.HELP_TITLE);
        String substitution = messages.text(DugoutLabel.HELP_SUBSTITUTION, DugoutKeyword.SUBSTITUTION.word());
        String formation = messages.text(DugoutLabel.HELP_FORMATION, DugoutKeyword.FORMATION.word());
        String allowedStyles = StyleWord.allWords();
        String style = messages.text(DugoutLabel.HELP_STYLE, DugoutKeyword.STYLE.word(), allowedStyles);
        String undo = messages.text(DugoutLabel.HELP_UNDO, DugoutKeyword.UNDO.word());
        String help = messages.text(DugoutLabel.HELP_HELP, DugoutKeyword.HELP.word());
        String redraw = messages.text(DugoutLabel.HELP_REDRAW);
        String resume = messages.text(DugoutLabel.HELP_RESUME, DugoutKeyword.RESUME.word());
        return List.of(title, substitution, formation, style, undo, help, redraw, resume);
    }

    String formationLabels(List<Deployment> formations) {
        return formations.stream()
                .map(Deployment::label)
                .collect(Collectors.joining(LIST_SEPARATOR));
    }

    String promptLine() {
        return messages.text(DugoutLabel.PROMPT);
    }

    String problemLine(InvalidDugoutCommandException exception) {
        DugoutProblem problem = exception.problem();
        return messages.text(problem, exception.arguments());
    }

    String proposalLine(FormationProposal proposal) {
        String yes = DugoutAnswer.YES.word();
        String no = DugoutAnswer.NO.word();
        return messages.text(DugoutLabel.PROPOSAL, proposal.text(), yes, no);
    }

    String confirmAgainLine() {
        String yes = DugoutAnswer.YES.word();
        String no = DugoutAnswer.NO.word();
        return messages.text(DugoutLabel.CONFIRM_AGAIN, yes, no);
    }

    String declinedLine() {
        return messages.text(DugoutLabel.DECLINED);
    }

    private List<String> describeSection(RosterSection section, RosterWidths widths) {
        List<String> rows = section.rows().stream()
                .map(row -> describeRow(section.kind(), row, widths))
                .toList();
        List<String> titleRow = List.of(section.title());
        return Stream.concat(titleRow.stream(), rows.stream()).toList();
    }

    private String describeRow(RosterKind kind, RosterRow row, RosterWidths widths) {
        return switch (kind) {
            case ON_PITCH -> describePitchRow(row, widths);
            case ON_BENCH -> describeBenchRow(row, widths);
            case UNAVAILABLE -> describeUnavailableRow(row, widths);
        };
    }

    private String describePitchRow(RosterRow row, RosterWidths widths) {
        String number = describeNumber(row);
        String name = padRight(row.name(), widths.name());
        String position = padRight(row.position(), widths.position());
        String mark = describeOutOfPositionMark(row);
        String stars = describeStars(row);
        String line = messages.text(DugoutLabel.PITCH_ROW, number, name, mark, position, stars, row.fatigue(),
                row.caution());
        return line.stripTrailing();
    }

    private String describeBenchRow(RosterRow row, RosterWidths widths) {
        String number = describeNumber(row);
        String name = padRight(row.name(), widths.name());
        String role = padRight(row.role(), widths.role());
        String stars = describeStars(row);
        return messages.text(DugoutLabel.BENCH_ROW, number, name, role, stars);
    }

    private String describeUnavailableRow(RosterRow row, RosterWidths widths) {
        String number = describeNumber(row);
        String name = padRight(row.name(), widths.name());
        return messages.text(DugoutLabel.UNAVAILABLE_ROW, number, name, row.unavailableReason());
    }

    private String describeNumber(RosterRow row) {
        String number = String.valueOf(row.number());
        return padLeft(number, NUMBER_WIDTH);
    }

    private String describeOutOfPositionMark(RosterRow row) {
        if (row.outOfPosition()) {
            return OUT_OF_POSITION_MARK;
        }
        return SPACE;
    }

    private String describeStars(RosterRow row) {
        int emptyStars = StarRater.MAX_STARS - row.stars();
        return FILLED_STAR.repeat(row.stars()) + EMPTY_STAR.repeat(emptyStars);
    }

    private RosterWidths measureRoster(List<RosterSection> sections) {
        List<RosterRow> rows = rowsOf(sections, section -> true);
        List<RosterRow> rowsOnPitch = rowsOf(sections, section -> section.kind() == RosterKind.ON_PITCH);
        int name = findWidest(rows, RosterRow::name);
        int position = findWidest(rowsOnPitch, RosterRow::position);
        int role = findWidest(rows, RosterRow::role);
        return new RosterWidths(name, position, role);
    }

    private List<RosterRow> rowsOf(List<RosterSection> sections, Predicate<RosterSection> belongs) {
        return sections.stream()
                .filter(belongs)
                .flatMap(section -> section.rows().stream())
                .toList();
    }

    private int findWidest(List<RosterRow> rows, Function<RosterRow, String> text) {
        return rows.stream()
                .map(text)
                .mapToInt(String::length)
                .max()
                .orElse(0);
    }

    private record RosterWidths(int name, int position, int role) {
    }

    private String padRight(String text, int width) {
        int missing = Math.max(0, width - text.length());
        return text + SPACE.repeat(missing);
    }

    private String padLeft(String text, int width) {
        int missing = Math.max(0, width - text.length());
        return SPACE.repeat(missing) + text;
    }
}
