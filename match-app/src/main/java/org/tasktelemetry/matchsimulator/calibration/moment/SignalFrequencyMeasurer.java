package org.tasktelemetry.matchsimulator.calibration.moment;

import java.util.List;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.summary.analysis.moment.BenchSignal;
import org.tasktelemetry.matchsimulator.summary.analysis.moment.MomentKind;

final class SignalFrequencyMeasurer {

    private final List<List<BenchSignal>> signalsPerTeamMatch;

    SignalFrequencyMeasurer(List<List<BenchSignal>> signalsPerTeamMatch) {
        Objects.requireNonNull(signalsPerTeamMatch, "signals must not be null");
        this.signalsPerTeamMatch = signalsPerTeamMatch.stream()
                .map(List::copyOf)
                .toList();
    }

    int teamMatchCount() {
        return signalsPerTeamMatch.size();
    }

    int maximumSignalCount() {
        return signalsPerTeamMatch.stream()
                .mapToInt(List::size)
                .max()
                .orElse(0);
    }

    double shareOfTeamMatchesWithSignalCount(int signalCount) {
        long matching = signalsPerTeamMatch.stream()
                .filter(signals -> signals.size() == signalCount)
                .count();
        return (double) matching / teamMatchCount();
    }

    double signalsPerTeamMatch() {
        List<BenchSignal> signals = allSignals();
        return (double) signals.size() / teamMatchCount();
    }

    int signalCountOfKind(MomentKind kind) {
        List<BenchSignal> ofKind = signalsOfKind(kind);
        return ofKind.size();
    }

    double signalsPerTeamMatchOfKind(MomentKind kind) {
        int count = signalCountOfKind(kind);
        return (double) count / teamMatchCount();
    }

    double averageRaisedMinuteOfKind(MomentKind kind) {
        return signalsOfKind(kind).stream()
                .mapToInt(BenchSignal::raisedAtMinute)
                .average()
                .orElse(Double.NaN);
    }

    private List<BenchSignal> allSignals() {
        return signalsPerTeamMatch.stream()
                .flatMap(List::stream)
                .toList();
    }

    private List<BenchSignal> signalsOfKind(MomentKind kind) {
        return allSignals().stream()
                .filter(signal -> signal.kind() == kind)
                .toList();
    }
}
