package org.tasktelemetry.matchsimulator.summary.report;

import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.function.BiFunction;
import java.util.stream.Stream;

import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.message.UserMessages;
import org.tasktelemetry.matchsimulator.summary.MatchSummary;
import org.tasktelemetry.matchsimulator.summary.ScoredGoal;
import org.tasktelemetry.matchsimulator.summary.TimedOccurrence;

public final class MatchReportPresenter {

    private static final Comparator<ScoredGoal> GOALS_BY_SIDE = Comparator.comparing(ScoredGoal::side);
    private static final Comparator<TimedOccurrence> OCCURRENCES_BY_SIDE =
            Comparator.comparing(TimedOccurrence::side);

    private final UserMessages messages;

    public MatchReportPresenter(UserMessages messages) {
        this.messages = Objects.requireNonNull(messages, "messages must not be null");
    }

    public static MatchReportPresenter italian() {
        UserMessages italian = UserMessages.italian();
        return new MatchReportPresenter(italian);
    }

    public MatchReportView reportOf(MatchSummary summary, String homeName, String awayName) {
        Objects.requireNonNull(summary, "summary must not be null");
        Objects.requireNonNull(homeName, "home name must not be null");
        Objects.requireNonNull(awayName, "away name must not be null");
        TeamLabels labels = new TeamLabels(homeName, awayName);
        ReportSection goals = describeGoals(summary, labels);
        ReportSection yellowCards = describeYellowCards(summary, labels);
        ReportSection dismissals = describeDismissals(summary, labels);
        ReportSection injuries = describeInjuries(summary, labels);
        ReportSection substitutions = describeSubstitutions(summary, labels);
        List<ReportSection> sections = Stream.of(goals, yellowCards, dismissals, injuries, substitutions)
                .filter(ReportSection::hasLines)
                .toList();
        return new MatchReportView(sections);
    }

    private ReportSection describeGoals(MatchSummary summary, TeamLabels labels) {
        List<String> lines = summary.goals().stream()
                .sorted(GOALS_BY_SIDE)
                .map(goal -> describeGoal(goal, labels))
                .toList();
        String title = messages.text(ReportText.GOALS_TITLE);
        return new ReportSection(title, lines);
    }

    private String describeGoal(ScoredGoal goal, TeamLabels labels) {
        String teamName = labels.of(goal.side());
        String minute = goal.time().display();
        String scorer = goal.scorer().name();
        ReportText line = goal.penalty() ? ReportText.PENALTY_GOAL_LINE : ReportText.PLAYER_LINE;
        return messages.text(line, minute, scorer, teamName);
    }

    private ReportSection describeYellowCards(MatchSummary summary, TeamLabels labels) {
        List<String> lines = linesOf(summary, TimedOccurrence.YellowCard.class, this::describePlayerLine, labels);
        String title = messages.text(ReportText.YELLOW_CARDS_TITLE);
        return new ReportSection(title, lines);
    }

    private ReportSection describeDismissals(MatchSummary summary, TeamLabels labels) {
        List<String> lines = linesOf(summary, TimedOccurrence.Dismissal.class, this::describeDismissal, labels);
        String title = messages.text(ReportText.DISMISSALS_TITLE);
        return new ReportSection(title, lines);
    }

    private String describeDismissal(TimedOccurrence.Dismissal dismissal, String teamName) {
        if (dismissal.secondYellow()) {
            return describeLine(ReportText.DOUBLE_YELLOW_LINE, dismissal, teamName);
        }
        return describePlayerLine(dismissal, teamName);
    }

    private ReportSection describeInjuries(MatchSummary summary, TeamLabels labels) {
        List<String> lines = linesOf(summary, TimedOccurrence.Injury.class, this::describeInjury, labels);
        String title = messages.text(ReportText.INJURIES_TITLE);
        return new ReportSection(title, lines);
    }

    private String describeInjury(TimedOccurrence.Injury injury, String teamName) {
        String minute = injury.time().display();
        String player = injury.player().name();
        String severity = messages.text(injury.severity());
        return messages.text(ReportText.INJURY_LINE, minute, player, teamName, severity);
    }

    private ReportSection describeSubstitutions(MatchSummary summary, TeamLabels labels) {
        List<String> lines = linesOf(summary, TimedOccurrence.Substitution.class, this::describeSubstitution, labels);
        String title = messages.text(ReportText.SUBSTITUTIONS_TITLE);
        return new ReportSection(title, lines);
    }

    private String describeSubstitution(TimedOccurrence.Substitution substitution, String teamName) {
        String minute = substitution.time().display();
        String leaving = substitution.leaving().name();
        String entering = substitution.entering().name();
        return messages.text(ReportText.SUBSTITUTION_LINE, minute, leaving, entering, teamName);
    }

    private String describePlayerLine(TimedOccurrence occurrence, String teamName) {
        return describeLine(ReportText.PLAYER_LINE, occurrence, teamName);
    }

    private String describeLine(ReportText line, TimedOccurrence occurrence, String teamName) {
        String minute = occurrence.time().display();
        String player = occurrence.player().name();
        return messages.text(line, minute, player, teamName);
    }

    private <T extends TimedOccurrence> List<String> linesOf(MatchSummary summary, Class<T> kind,
            BiFunction<T, String, String> describe, TeamLabels labels) {
        return summary.occurrences().stream()
                .filter(kind::isInstance)
                .map(kind::cast)
                .sorted(OCCURRENCES_BY_SIDE)
                .map(occurrence -> describeOccurrence(occurrence, describe, labels))
                .toList();
    }

    private <T extends TimedOccurrence> String describeOccurrence(T occurrence,
            BiFunction<T, String, String> describe, TeamLabels labels) {
        String teamName = labels.of(occurrence.side());
        return describe.apply(occurrence, teamName);
    }

    private record TeamLabels(String home, String away) {

        String of(MatchSide side) {
            return switch (side) {
                case HOME -> home;
                case AWAY -> away;
            };
        }
    }
}
