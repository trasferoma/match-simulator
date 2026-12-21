package org.tasktelemetry.matchsimulator.summary.report;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

import org.tasktelemetry.matchsimulator.engine.team.PlayStyle;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.message.UserMessages;
import org.tasktelemetry.matchsimulator.summary.analysis.CoachAdvice;
import org.tasktelemetry.matchsimulator.summary.analysis.Figure;
import org.tasktelemetry.matchsimulator.summary.analysis.FigureName;
import org.tasktelemetry.matchsimulator.summary.analysis.moment.BenchSignal;
import org.tasktelemetry.matchsimulator.summary.analysis.moment.MomentBaseFigures;
import org.tasktelemetry.matchsimulator.summary.analysis.moment.MomentFinding;
import org.tasktelemetry.matchsimulator.summary.analysis.moment.MomentKind;
import org.tasktelemetry.matchsimulator.summary.analysis.moment.MomentLevel;
import org.tasktelemetry.matchsimulator.summary.analysis.moment.MomentReading;
import org.tasktelemetry.matchsimulator.summary.analysis.moment.ReadingScope;

public final class MomentReadingPresenter {

    private static final String NO_TEXT = "";
    private static final Object[] NO_ARGUMENTS = new Object[0];
    private static final String TWO_DECIMALS = "%.2f";
    private static final int PERCENT = 100;
    private static final int EIGHT = 8;
    private static final int ELEVEN = 11;
    private static final int EIGHTY = 80;
    private static final int NINETY = 90;

    private static final List<FigureName> ZONE_FIGURES = List.of(FigureName.DUELS_WON_BENEFICIARY,
            FigureName.DUELS_WON_OTHER, FigureName.POSSESSION_BENEFICIARY, FigureName.POSSESSION_OTHER);
    private static final List<FigureName> CHANCES_FIGURES = List.of(FigureName.XG_BENEFICIARY,
            FigureName.XG_OTHER);

    private final UserMessages messages;

    public MomentReadingPresenter(UserMessages messages) {
        this.messages = Objects.requireNonNull(messages, "messages must not be null");
    }

    public static MomentReadingPresenter italian() {
        UserMessages italian = UserMessages.italian();
        return new MomentReadingPresenter(italian);
    }

    public MomentReadingView readingOf(MomentReading reading) {
        Objects.requireNonNull(reading, "reading must not be null");
        String title = describeTitle(reading);
        List<MomentReadingView.Line> lines = describeLines(reading);
        String emptyText = describeEmptyText(reading);
        String baseLine = describeBaseLine(reading);
        return new MomentReadingView(title, lines, emptyText, baseLine);
    }

    public String labelOf(BenchSignal signal) {
        Objects.requireNonNull(signal, "signal must not be null");
        MomentText labelText = MomentText.labelOf(signal.kind());
        return messages.text(labelText);
    }

    private String describeTitle(MomentReading reading) {
        if (reading.scope() == ReadingScope.FIRST_HALF) {
            return messages.text(MomentText.TITLE_FIRST_HALF);
        }
        return messages.text(MomentText.TITLE_RECENT, reading.coveredMinutes());
    }

    private List<MomentReadingView.Line> describeLines(MomentReading reading) {
        return reading.findings().stream()
                .map(finding -> describeLine(finding, reading))
                .toList();
    }

    private MomentReadingView.Line describeLine(MomentFinding finding, MomentReading reading) {
        String text = describeFinding(finding, reading);
        String adviceText = describeAdvice(finding);
        boolean isCritical = finding.level() == MomentLevel.CRITICAL;
        return new MomentReadingView.Line(text, adviceText, isCritical);
    }

    private String describeFinding(MomentFinding finding, MomentReading reading) {
        MomentText findingText = MomentText.findingOf(finding, reading.viewpoint());
        Object[] arguments = findingArguments(finding);
        return messages.text(findingText, arguments);
    }

    private Object[] findingArguments(MomentFinding finding) {
        if (finding.kind() == MomentKind.CHANCES) {
            return formatFigures(finding, CHANCES_FIGURES);
        }
        return formatFigures(finding, ZONE_FIGURES);
    }

    private Object[] formatFigures(MomentFinding finding, List<FigureName> names) {
        return names.stream()
                .map(name -> formatFigure(finding, name))
                .toArray();
    }

    private String formatFigure(MomentFinding finding, FigureName name) {
        double value = valueOf(finding, name);
        return switch (name) {
            case DUELS_WON_BENEFICIARY, DUELS_WON_OTHER, POSSESSION_BENEFICIARY, POSSESSION_OTHER ->
                    formatPercentWithArticle(value);
            case XG_BENEFICIARY, XG_OTHER -> formatTwoDecimals(value);
            default -> throw new IllegalStateException("figure " + name + " is not shown by the moment reading");
        };
    }

    private double valueOf(MomentFinding finding, FigureName name) {
        return finding.figures().stream()
                .filter(figure -> figure.name() == name)
                .findFirst()
                .map(Figure::value)
                .orElseThrow(() -> new IllegalStateException(
                        "finding " + finding.kind() + " has no figure " + name));
    }

    private String describeAdvice(MomentFinding finding) {
        return finding.advice()
                .map(advice -> describeAdvice(advice, finding))
                .orElse(NO_TEXT);
    }

    private String describeAdvice(CoachAdvice advice, MomentFinding finding) {
        AnalysisText adviceText = AnalysisText.adviceOf(advice);
        Object[] arguments = adviceArguments(advice, finding);
        return messages.text(adviceText, arguments);
    }

    private Object[] adviceArguments(CoachAdvice advice, MomentFinding finding) {
        return switch (advice) {
            case REINFORCE_SECTOR_NUMBERS, REINFORCE_SECTOR_QUALITY -> advisedSectorArguments(finding);
            case CHANGE_STYLE -> advisedStyleArguments(finding);
            case COVER_AGAINST_COUNTER_ATTACKS, REPEAT_STYLE_CHANGE, AVOID_STYLE_CHANGE, KEEP_WHAT_WORKS ->
                    NO_ARGUMENTS;
        };
    }

    private Object[] advisedSectorArguments(MomentFinding finding) {
        Role sector = requiredOf(finding.adviceSector(), finding, "advice sector");
        String sectorText = messages.text(sector);
        return new Object[] { sectorText };
    }

    private Object[] advisedStyleArguments(MomentFinding finding) {
        PlayStyle style = requiredOf(finding.advisedStyle(), finding, "advised style");
        String styleText = messages.text(style);
        return new Object[] { styleText };
    }

    private String describeEmptyText(MomentReading reading) {
        if (!reading.findings().isEmpty()) {
            return NO_TEXT;
        }
        if (reading.tooEarly()) {
            return messages.text(MomentText.EMPTY_TOO_EARLY);
        }
        return messages.text(MomentText.EMPTY_NO_SIGNAL);
    }

    private String describeBaseLine(MomentReading reading) {
        boolean showsBaseLine = reading.findings().isEmpty() && !reading.tooEarly();
        if (!showsBaseLine) {
            return NO_TEXT;
        }
        MomentBaseFigures base = reading.baseFigures();
        String possession = formatPercent(base.possessionShare());
        String expectedGoals = formatTwoDecimals(base.expectedGoals());
        String opponentExpectedGoals = formatTwoDecimals(base.opponentExpectedGoals());
        return messages.text(MomentText.BASE_LINE, possession, expectedGoals, opponentExpectedGoals);
    }

    private String formatPercentWithArticle(double share) {
        long percent = Math.round(share * PERCENT);
        String percentText = String.valueOf(percent);
        if (isReadWithVowelInitial(percent)) {
            return messages.text(MomentText.SHARE_WITH_ELIDED_ARTICLE, percentText);
        }
        return messages.text(MomentText.SHARE_WITH_ARTICLE, percentText);
    }

    private boolean isReadWithVowelInitial(long percent) {
        boolean isEight = percent == EIGHT;
        boolean isEleven = percent == ELEVEN;
        boolean isInTheEighties = percent >= EIGHTY && percent < NINETY;
        return isEight || isEleven || isInTheEighties;
    }

    private String formatPercent(double share) {
        long percent = Math.round(share * PERCENT);
        return String.valueOf(percent);
    }

    private String formatTwoDecimals(double value) {
        return String.format(Locale.ITALIAN, TWO_DECIMALS, value);
    }

    private <T> T requiredOf(Optional<T> value, MomentFinding finding, String description) {
        return value.orElseThrow(() -> new IllegalStateException(
                "finding " + finding.kind() + " has no " + description));
    }
}
