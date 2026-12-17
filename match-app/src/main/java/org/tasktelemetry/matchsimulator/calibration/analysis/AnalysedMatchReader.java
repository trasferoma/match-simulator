package org.tasktelemetry.matchsimulator.calibration.analysis;

import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.event.MatchEvent;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.engine.team.Team;
import org.tasktelemetry.matchsimulator.live.PreparedMatch;
import org.tasktelemetry.matchsimulator.narration.TeamNames;
import org.tasktelemetry.matchsimulator.summary.MatchSummary;
import org.tasktelemetry.matchsimulator.summary.MatchSummaryCalculator;
import org.tasktelemetry.matchsimulator.summary.analysis.AnalysisConfig;
import org.tasktelemetry.matchsimulator.summary.analysis.IndicatorGaps;
import org.tasktelemetry.matchsimulator.summary.analysis.IndicatorGapsCalculator;
import org.tasktelemetry.matchsimulator.summary.analysis.MatchAnalysis;
import org.tasktelemetry.matchsimulator.summary.analysis.MatchAnalysisCalculator;
import org.tasktelemetry.matchsimulator.summary.analysis.MatchIndicators;
import org.tasktelemetry.matchsimulator.summary.analysis.MatchIndicatorsCalculator;
import org.tasktelemetry.matchsimulator.summary.analysis.StyleAdvantages;

final class AnalysedMatchReader {

    private final MatchSummaryCalculator summaryCalculator;
    private final MatchIndicatorsCalculator indicatorsCalculator;
    private final IndicatorGapsCalculator gapsCalculator;
    private final MatchAnalysisCalculator analysisCalculator;

    AnalysedMatchReader(AnalysisConfig config) {
        Objects.requireNonNull(config, "analysis config must not be null");
        StyleAdvantages styleAdvantages = config.styleAdvantages();
        this.summaryCalculator = new MatchSummaryCalculator();
        this.indicatorsCalculator = new MatchIndicatorsCalculator(config);
        Map<Role, Integer> referenceMen = config.referenceMen();
        this.gapsCalculator = new IndicatorGapsCalculator(styleAdvantages, referenceMen);
        this.analysisCalculator = new MatchAnalysisCalculator(config);
    }

    AnalysedMatch read(PreparedMatch prepared, long seed, List<MatchEvent> events) {
        Team home = prepared.home();
        Team away = prepared.away();
        TeamNames names = prepared.names();
        MatchSummary summary = summaryCalculator.summarize(events);
        MatchIndicators indicators = indicatorsCalculator.calculate(events, home, away);
        IndicatorGaps homeGaps = gapsCalculator.gapsSeenBy(indicators, MatchSide.HOME);
        IndicatorGaps awayGaps = gapsCalculator.gapsSeenBy(indicators, MatchSide.AWAY);
        MatchAnalysis analysis = analysisCalculator.analyze(summary, events, home, away);
        return new AnalysedMatch(names.home(), names.away(), seed, indicators, homeGaps, awayGaps, analysis);
    }
}
