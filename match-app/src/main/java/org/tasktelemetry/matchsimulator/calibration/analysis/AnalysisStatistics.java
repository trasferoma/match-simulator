package org.tasktelemetry.matchsimulator.calibration.analysis;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.summary.analysis.CauseKind;
import org.tasktelemetry.matchsimulator.summary.analysis.EventEffect;
import org.tasktelemetry.matchsimulator.summary.analysis.IndicatorGap;
import org.tasktelemetry.matchsimulator.summary.analysis.IndicatorGaps;
import org.tasktelemetry.matchsimulator.summary.analysis.MatchCause;
import org.tasktelemetry.matchsimulator.summary.analysis.SideAnalysis;

final class AnalysisStatistics {

    private static final Map<IndicatorGap, CauseKind> EFFECT_KIND_OF = effectKinds();
    private static final int SIDES_PER_MATCH = 2;

    private final List<AnalysedMatch> matches;

    AnalysisStatistics(List<AnalysedMatch> matches) {
        Objects.requireNonNull(matches, "matches must not be null");
        this.matches = List.copyOf(matches);
    }

    int matchCount() {
        return matches.size();
    }

    int analysisCount() {
        return matches.size() * SIDES_PER_MATCH;
    }

    IndicatorDistribution distributionOf(IndicatorGap indicator) {
        Optional<CauseKind> effectKind = effectKindOf(indicator);
        if (effectKind.isPresent()) {
            CauseKind kind = effectKind.get();
            List<Double> changes = effectChangesOf(kind);
            return new IndicatorDistribution(changes);
        }
        List<Double> gaps = gapsOfBothViewpoints(indicator);
        return new IndicatorDistribution(gaps);
    }

    int maximumCauseCount() {
        return sideAnalyses().stream()
                .mapToInt(analysis -> analysis.causes().size())
                .max()
                .orElse(0);
    }

    double shareOfAnalysesWithCauseCount(int causeCount) {
        long matching = sideAnalyses().stream()
                .filter(analysis -> analysis.causes().size() == causeCount)
                .count();
        return (double) matching / analysisCount();
    }

    double shareOfAnalysesWithCauseKind(CauseKind kind) {
        long matching = sideAnalyses().stream()
                .filter(analysis -> hasCauseOfKind(analysis, kind))
                .count();
        return (double) matching / analysisCount();
    }

    private static Map<IndicatorGap, CauseKind> effectKinds() {
        Map<IndicatorGap, CauseKind> kinds = new EnumMap<>(IndicatorGap.class);
        kinds.put(IndicatorGap.EFFECT_DISMISSAL, CauseKind.DISMISSAL);
        kinds.put(IndicatorGap.EFFECT_INJURY, CauseKind.INJURY);
        kinds.put(IndicatorGap.EFFECT_STYLE_CHANGE, CauseKind.STYLE_CHANGE);
        return kinds;
    }

    private Optional<CauseKind> effectKindOf(IndicatorGap indicator) {
        CauseKind kind = EFFECT_KIND_OF.get(indicator);
        return Optional.ofNullable(kind);
    }

    private List<Double> gapsOfBothViewpoints(IndicatorGap indicator) {
        List<Double> gaps = new ArrayList<>();
        for (AnalysedMatch match : matches) {
            double homeGap = match.homeGaps().gap(indicator);
            double awayGap = match.awayGaps().gap(indicator);
            gaps.add(homeGap);
            gaps.add(awayGap);
        }
        return gaps;
    }

    private List<Double> effectChangesOf(CauseKind kind) {
        List<Double> changes = new ArrayList<>();
        for (AnalysedMatch match : matches) {
            IndicatorGaps gaps = match.homeGaps();
            for (EventEffect effect : gaps.effects()) {
                if (effect.kind() == kind) {
                    double change = effect.gapPer10After() - effect.gapPer10Before();
                    changes.add(change);
                }
            }
        }
        return changes;
    }

    private List<SideAnalysis> sideAnalyses() {
        List<SideAnalysis> analyses = new ArrayList<>();
        for (AnalysedMatch match : matches) {
            SideAnalysis home = match.analysis().of(MatchSide.HOME);
            SideAnalysis away = match.analysis().of(MatchSide.AWAY);
            analyses.add(home);
            analyses.add(away);
        }
        return analyses;
    }

    private boolean hasCauseOfKind(SideAnalysis analysis, CauseKind kind) {
        return analysis.causes().stream()
                .map(MatchCause::kind)
                .anyMatch(causeKind -> causeKind == kind);
    }
}
