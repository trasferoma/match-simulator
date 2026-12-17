package org.tasktelemetry.matchsimulator.calibration.analysis;

import java.util.Objects;

import org.tasktelemetry.matchsimulator.summary.analysis.IndicatorGaps;
import org.tasktelemetry.matchsimulator.summary.analysis.MatchAnalysis;
import org.tasktelemetry.matchsimulator.summary.analysis.MatchIndicators;

record AnalysedMatch(String homeName, String awayName, long seed, MatchIndicators indicators,
        IndicatorGaps homeGaps, IndicatorGaps awayGaps, MatchAnalysis analysis) {

    AnalysedMatch {
        Objects.requireNonNull(homeName, "home name must not be null");
        Objects.requireNonNull(awayName, "away name must not be null");
        Objects.requireNonNull(indicators, "indicators must not be null");
        Objects.requireNonNull(homeGaps, "home gaps must not be null");
        Objects.requireNonNull(awayGaps, "away gaps must not be null");
        Objects.requireNonNull(analysis, "analysis must not be null");
    }
}
