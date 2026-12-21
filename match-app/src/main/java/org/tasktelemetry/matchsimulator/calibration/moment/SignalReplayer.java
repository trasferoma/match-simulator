package org.tasktelemetry.matchsimulator.calibration.moment;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.event.MatchEvent;
import org.tasktelemetry.matchsimulator.summary.analysis.AnalysisConfig;
import org.tasktelemetry.matchsimulator.summary.analysis.moment.BenchSignal;
import org.tasktelemetry.matchsimulator.summary.analysis.moment.BenchSignalListener;
import org.tasktelemetry.matchsimulator.summary.analysis.moment.MomentReadingConfig;
import org.tasktelemetry.matchsimulator.summary.analysis.moment.MomentWatcher;

final class SignalReplayer {

    private final AnalysisConfig analysis;
    private final MomentReadingConfig reading;

    SignalReplayer(AnalysisConfig analysis, MomentReadingConfig reading) {
        this.analysis = Objects.requireNonNull(analysis, "analysis config must not be null");
        this.reading = Objects.requireNonNull(reading, "moment reading config must not be null");
    }

    List<List<BenchSignal>> replay(PlayedMatchEvents match) {
        List<BenchSignal> homeSignals = replaySeenBy(match, MatchSide.HOME);
        List<BenchSignal> awaySignals = replaySeenBy(match, MatchSide.AWAY);
        return List.of(homeSignals, awaySignals);
    }

    List<BenchSignal> replaySeenBy(PlayedMatchEvents match, MatchSide viewpoint) {
        SignalCollector collector = new SignalCollector();
        MomentWatcher watcher = new MomentWatcher(match.home(), match.away(), viewpoint, analysis, reading,
                collector);
        for (List<MatchEvent> batch : match.batches()) {
            watcher.eventsSeen(batch);
        }
        return collector.signals();
    }

    private static final class SignalCollector implements BenchSignalListener {

        private final List<BenchSignal> signals = new ArrayList<>();

        @Override
        public void signalRaised(BenchSignal signal) {
            signals.add(signal);
        }

        @Override
        public void signalCleared() {
        }

        List<BenchSignal> signals() {
            return List.copyOf(signals);
        }
    }
}
