package org.tasktelemetry.matchsimulator.calibration.moment;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.calibration.analysis.IndicatorDistribution;
import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.event.MatchEvent;
import org.tasktelemetry.matchsimulator.summary.analysis.AnalysisConfig;
import org.tasktelemetry.matchsimulator.summary.analysis.moment.KindThresholds;
import org.tasktelemetry.matchsimulator.summary.analysis.moment.MomentFinding;
import org.tasktelemetry.matchsimulator.summary.analysis.moment.MomentKind;
import org.tasktelemetry.matchsimulator.summary.analysis.moment.MomentReader;
import org.tasktelemetry.matchsimulator.summary.analysis.moment.MomentReading;
import org.tasktelemetry.matchsimulator.summary.analysis.moment.MomentReadingConfig;
import org.tasktelemetry.matchsimulator.summary.analysis.moment.MomentThresholds;
import org.tasktelemetry.matchsimulator.summary.analysis.moment.ReadingScope;

final class MomentDistributionMeasurer {

    private static final double PROBE_NOTICE = 1e-9;
    private static final double PROBE_CRITICAL = 2e-9;
    private static final double NO_FINDING_VALUE = 0.0;

    private final AnalysisConfig analysis;
    private final MomentReadingConfig probeConfig;
    private final Map<ReadingScope, Map<MomentKind, List<Double>>> magnitudes = emptyMagnitudes();

    MomentDistributionMeasurer(MomentBenchConfig config, AnalysisConfig analysis) {
        Objects.requireNonNull(config, "config must not be null");
        this.analysis = Objects.requireNonNull(analysis, "analysis config must not be null");
        MomentReadingConfig reading = config.readingConfig();
        this.probeConfig = probeOf(reading);
    }

    void observe(PlayedMatchEvents match) {
        Objects.requireNonNull(match, "match must not be null");
        MomentReader reader = new MomentReader(match.home(), match.away(), analysis, probeConfig);
        List<MatchEvent> events = match.events();
        List<List<MatchEvent>> checks = match.eventsAtChecks(probeConfig.minimumPlayedMinutes(),
                probeConfig.checkEveryMinutes());
        for (MatchSide viewpoint : MatchSide.values()) {
            MomentReading firstHalf = reader.read(events, viewpoint, ReadingScope.FIRST_HALF);
            recordMagnitudes(firstHalf);
            for (List<MatchEvent> checked : checks) {
                MomentReading recent = reader.read(checked, viewpoint, ReadingScope.RECENT);
                recordMagnitudes(recent);
            }
        }
    }

    IndicatorDistribution distributionOf(ReadingScope scope, MomentKind kind) {
        List<Double> values = magnitudes.get(scope).get(kind);
        return new IndicatorDistribution(values);
    }

    private void recordMagnitudes(MomentReading reading) {
        Map<MomentKind, List<Double>> ofScope = magnitudes.get(reading.scope());
        for (MomentKind kind : MomentKind.values()) {
            double magnitude = magnitudeOf(reading, kind);
            ofScope.get(kind).add(magnitude);
        }
    }

    private double magnitudeOf(MomentReading reading, MomentKind kind) {
        return reading.allFindings().stream()
                .filter(finding -> finding.kind() == kind)
                .mapToDouble(MomentFinding::value)
                .findFirst()
                .orElse(NO_FINDING_VALUE);
    }

    private static Map<ReadingScope, Map<MomentKind, List<Double>>> emptyMagnitudes() {
        Map<ReadingScope, Map<MomentKind, List<Double>>> byScope = new EnumMap<>(ReadingScope.class);
        for (ReadingScope scope : ReadingScope.values()) {
            Map<MomentKind, List<Double>> byKind = new EnumMap<>(MomentKind.class);
            for (MomentKind kind : MomentKind.values()) {
                List<Double> noValues = new ArrayList<>();
                byKind.put(kind, noValues);
            }
            byScope.put(scope, byKind);
        }
        return byScope;
    }

    private static MomentReadingConfig probeOf(MomentReadingConfig reading) {
        MomentThresholds probeThresholds = new MomentThresholds(PROBE_NOTICE, PROBE_CRITICAL);
        KindThresholds everyValueCounts = new KindThresholds(probeThresholds, probeThresholds);
        Map<MomentKind, KindThresholds> thresholds = new EnumMap<>(MomentKind.class);
        for (MomentKind kind : MomentKind.values()) {
            thresholds.put(kind, everyValueCounts);
        }
        return new MomentReadingConfig(reading.recentWindowMinutes(), reading.minimumPlayedMinutes(),
                reading.checkEveryMinutes(), reading.maxFindings(), thresholds, reading.quietMinutes(),
                reading.levers(), reading.priority());
    }
}
