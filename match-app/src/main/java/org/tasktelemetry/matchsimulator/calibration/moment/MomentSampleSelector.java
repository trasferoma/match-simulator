package org.tasktelemetry.matchsimulator.calibration.moment;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;

import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.event.EventType;
import org.tasktelemetry.matchsimulator.engine.event.MatchEvent;
import org.tasktelemetry.matchsimulator.summary.analysis.AnalysisConfig;
import org.tasktelemetry.matchsimulator.summary.analysis.moment.BenchSignal;
import org.tasktelemetry.matchsimulator.summary.analysis.moment.MomentReader;
import org.tasktelemetry.matchsimulator.summary.analysis.moment.MomentReading;
import org.tasktelemetry.matchsimulator.summary.analysis.moment.MomentReadingConfig;
import org.tasktelemetry.matchsimulator.summary.analysis.moment.ReadingScope;

final class MomentSampleSelector {

    private static final Set<SampleReason> REASONS = EnumSet.allOf(SampleReason.class);

    private final AnalysisConfig analysis;
    private final MomentReadingConfig reading;
    private final SignalReplayer replayer;
    private final int sampleCount;
    private final int samplesPerReason;
    private final Map<SampleReason, List<MomentSample>> chosen = new EnumMap<>(SampleReason.class);

    MomentSampleSelector(MomentBenchConfig config, AnalysisConfig analysis, SignalReplayer replayer) {
        Objects.requireNonNull(config, "config must not be null");
        this.analysis = Objects.requireNonNull(analysis, "analysis config must not be null");
        this.replayer = Objects.requireNonNull(replayer, "replayer must not be null");
        this.reading = config.readingConfig();
        this.sampleCount = config.sampleCount();
        this.samplesPerReason = Math.ceilDiv(sampleCount, REASONS.size());
        for (SampleReason reason : REASONS) {
            List<MomentSample> noSamples = new ArrayList<>();
            chosen.put(reason, noSamples);
        }
    }

    void consider(PlayedMatchEvents match) {
        Objects.requireNonNull(match, "match must not be null");
        if (isComplete()) {
            return;
        }
        MomentReader reader = new MomentReader(match.home(), match.away(), analysis, reading);
        for (MatchSide viewpoint : MatchSide.values()) {
            considerSeenBy(match, reader, viewpoint);
        }
    }

    List<MomentSample> samples() {
        return chosen.values().stream()
                .flatMap(List::stream)
                .toList();
    }

    private void considerSeenBy(PlayedMatchEvents match, MomentReader reader, MatchSide viewpoint) {
        if (isComplete()) {
            return;
        }
        List<MatchEvent> events = match.events();
        MomentReading halfTime = reader.read(events, viewpoint, ReadingScope.FIRST_HALF);
        List<BenchSignal> signals = replayer.replaySeenBy(match, viewpoint);
        SampleFacts facts = new SampleFacts(match, viewpoint, halfTime, signals);
        Optional<SampleReason> reason = REASONS.stream()
                .filter(this::hasRoomFor)
                .filter(candidate -> candidate.appliesTo(facts))
                .findFirst();
        reason.ifPresent(found -> choose(found, facts));
    }

    private void choose(SampleReason reason, SampleFacts facts) {
        MomentSample sample = new MomentSample(reason.description, facts.match(), facts.viewpoint());
        chosen.get(reason).add(sample);
    }

    private boolean hasRoomFor(SampleReason reason) {
        return chosen.get(reason).size() < samplesPerReason;
    }

    private boolean isComplete() {
        List<MomentSample> chosenSamples = samples();
        boolean hasEnoughSamples = chosenSamples.size() >= sampleCount;
        boolean isEveryReasonFull = REASONS.stream()
                .noneMatch(this::hasRoomFor);
        return hasEnoughSamples || isEveryReasonFull;
    }

    private record SampleFacts(PlayedMatchEvents match, MatchSide viewpoint, MomentReading halfTime,
            List<BenchSignal> signals) {

        boolean hasSignal() {
            return !signals.isEmpty();
        }

        boolean hasDismissal() {
            return match.events().stream()
                    .anyMatch(event -> isDismissal(event.type()));
        }

        boolean isQuietAtHalfTime() {
            return halfTime.allFindings().isEmpty();
        }

        boolean hasFindingsAgainst() {
            return halfTime.allFindings().stream()
                    .anyMatch(finding -> finding.beneficiary() != viewpoint);
        }

        boolean hasOnlyFindingsInFavour() {
            return !isQuietAtHalfTime() && !hasFindingsAgainst();
        }

        private static boolean isDismissal(EventType type) {
            return type == EventType.RED_CARD || type == EventType.SECOND_YELLOW_CARD;
        }
    }

    private enum SampleReason {
        SIGNAL("con un segnale sul bottone", SampleFacts::hasSignal),
        DISMISSAL("con un'espulsione", SampleFacts::hasDismissal),
        QUIET("senza rilievi all'intervallo", SampleFacts::isQuietAtHalfTime),
        AGAINST("con rilievi a sfavore all'intervallo", SampleFacts::hasFindingsAgainst),
        IN_FAVOUR("con rilievi solo a favore all'intervallo", SampleFacts::hasOnlyFindingsInFavour);

        private final String description;
        private final Predicate<SampleFacts> condition;

        SampleReason(String description, Predicate<SampleFacts> condition) {
            this.description = description;
            this.condition = condition;
        }

        boolean appliesTo(SampleFacts facts) {
            return condition.test(facts);
        }
    }
}
