package org.tasktelemetry.matchsimulator.calibration.analysis;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.summary.analysis.MatchAnalysis;
import org.tasktelemetry.matchsimulator.summary.analysis.SideIndicators;
import org.tasktelemetry.matchsimulator.summary.report.MatchAnalysisPresenter;
import org.tasktelemetry.matchsimulator.summary.report.MatchAnalysisView;

final class AnalysisSamplePrinter {

    private static final String SEPARATOR = "=".repeat(78);
    private static final String HEADER_FORMAT = "Partite analizzate da guardare: %d, seme base %d, %d stagioni";
    private static final String SAMPLE_TITLE_FORMAT = "Partita %d di %d, scelta per: %s";
    private static final String IDENTITY_FORMAT = "%s - %s, seme della partita %d. Analisi dal punto di vista di %s "
            + "(%s).";
    private static final String INDICATORS_FORMAT = "  %-7s xG %s, gol %d, possesso %d%%, uomini medi "
            + "difesa/centrocampo/attacco %s";
    private static final String SIDE_HOME = "casa";
    private static final String SIDE_AWAY = "ospite";
    private static final String SHOWN_TEXT_TITLE = "Testo mostrato nell'app:";
    private static final String INDENT = "  ";
    private static final String CAUSE_INDENT = "  - ";
    private static final String ADVICE_INDENT = "    ";
    private static final int PERCENT = 100;

    private final AnalysisBenchConfig config;
    private final MatchAnalysisPresenter presenter;

    AnalysisSamplePrinter(AnalysisBenchConfig config, MatchAnalysisPresenter presenter) {
        this.config = Objects.requireNonNull(config, "config must not be null");
        this.presenter = Objects.requireNonNull(presenter, "presenter must not be null");
    }

    String render(List<AnalysisSample> samples) {
        StringBuilder text = new StringBuilder();
        appendHeader(text, samples);
        for (int index = 0; index < samples.size(); index++) {
            AnalysisSample sample = samples.get(index);
            int number = index + 1;
            int total = samples.size();
            appendSample(text, number, total, sample);
        }
        return text.toString();
    }

    private void appendHeader(StringBuilder text, List<AnalysisSample> samples) {
        int total = samples.size();
        long baseSeed = config.baseSeed();
        int seasons = config.seasons();
        String header = String.format(Locale.ITALIAN, HEADER_FORMAT, total, baseSeed, seasons);
        appendLine(text, header);
    }

    private void appendSample(StringBuilder text, int number, int total, AnalysisSample sample) {
        SampleCandidate candidate = sample.candidate();
        AnalysedMatch match = candidate.match();
        appendLine(text, "");
        appendLine(text, SEPARATOR);
        String title = String.format(Locale.ITALIAN, SAMPLE_TITLE_FORMAT, number, total, sample.reason());
        appendLine(text, title);
        String identity = describeIdentity(candidate);
        String homeIndicators = describeIndicators(match, MatchSide.HOME);
        String awayIndicators = describeIndicators(match, MatchSide.AWAY);
        MatchAnalysisView view = viewOf(candidate);
        appendLine(text, identity);
        appendLine(text, homeIndicators);
        appendLine(text, awayIndicators);
        appendLine(text, "");
        appendLine(text, SHOWN_TEXT_TITLE);
        appendView(text, view);
    }

    private String describeIdentity(SampleCandidate candidate) {
        AnalysedMatch match = candidate.match();
        boolean isHomeViewpoint = candidate.viewpoint() == MatchSide.HOME;
        String viewpointName = isHomeViewpoint ? match.homeName() : match.awayName();
        String viewpointSide = isHomeViewpoint ? SIDE_HOME : SIDE_AWAY;
        return String.format(Locale.ITALIAN, IDENTITY_FORMAT, match.homeName(), match.awayName(), match.seed(),
                viewpointName, viewpointSide);
    }

    private String describeIndicators(AnalysedMatch match, MatchSide side) {
        SideIndicators indicators = match.indicators().of(side);
        String sideLabel = side == MatchSide.HOME ? SIDE_HOME : SIDE_AWAY;
        String expectedGoals = formatDecimal(indicators.expectedGoals());
        long possessionPercent = Math.round(indicators.overallPossessionShare() * PERCENT);
        Map<Role, Double> averageMen = indicators.averageMen();
        String men = describeMen(averageMen);
        return String.format(Locale.ITALIAN, INDICATORS_FORMAT, sideLabel, expectedGoals, indicators.goals(),
                possessionPercent, men);
    }

    private String describeMen(Map<Role, Double> averageMen) {
        double defendersMen = averageMen.get(Role.DEFENDER);
        double midfieldersMen = averageMen.get(Role.MIDFIELDER);
        double forwardsMen = averageMen.get(Role.FORWARD);
        String defenders = formatDecimal(defendersMen);
        String midfielders = formatDecimal(midfieldersMen);
        String forwards = formatDecimal(forwardsMen);
        return defenders + "/" + midfielders + "/" + forwards;
    }

    private MatchAnalysisView viewOf(SampleCandidate candidate) {
        AnalysedMatch match = candidate.match();
        MatchAnalysis analysis = match.analysis();
        return presenter.analysisOf(analysis, candidate.viewpoint(), match.homeName(), match.awayName());
    }

    private void appendView(StringBuilder text, MatchAnalysisView view) {
        appendIndented(text, INDENT, view.title());
        appendIndented(text, INDENT, view.resultLine());
        for (String lineupLine : view.lineupLines()) {
            appendIndented(text, INDENT, lineupLine);
        }
        appendIndented(text, INDENT, view.verdictLine());
        appendIfPresent(text, INDENT, view.shootoutNote());
        for (MatchAnalysisView.Cause cause : view.causes()) {
            appendCause(text, cause);
        }
        appendIfPresent(text, INDENT, view.emptyText());
        for (String baseLine : view.baseLines()) {
            appendIndented(text, INDENT, baseLine);
        }
    }

    private void appendCause(StringBuilder text, MatchAnalysisView.Cause cause) {
        appendIndented(text, CAUSE_INDENT, cause.title());
        for (String figureLine : cause.figureLines()) {
            appendIndented(text, ADVICE_INDENT, figureLine);
        }
        appendIfPresent(text, ADVICE_INDENT, cause.adviceText());
    }

    private void appendIfPresent(StringBuilder text, String indent, String line) {
        if (!line.isEmpty()) {
            appendIndented(text, indent, line);
        }
    }

    private void appendIndented(StringBuilder text, String indent, String line) {
        text.append(indent).append(line).append('\n');
    }

    private String formatDecimal(double value) {
        return String.format(Locale.ITALIAN, "%.2f", value);
    }

    private void appendLine(StringBuilder text, String line) {
        text.append(line).append('\n');
    }
}
