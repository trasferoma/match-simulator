package org.tasktelemetry.matchsimulator.narration.quick;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.tasktelemetry.matchsimulator.engine.MatchEngine;
import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.config.EngineConfig;
import org.tasktelemetry.matchsimulator.engine.event.EventType;
import org.tasktelemetry.matchsimulator.engine.event.MatchEvent;
import org.tasktelemetry.matchsimulator.live.LiveMatch;
import org.tasktelemetry.matchsimulator.live.MatchObserver;
import org.tasktelemetry.matchsimulator.live.PreparedMatch;
import org.tasktelemetry.matchsimulator.live.SilentObserver;
import org.tasktelemetry.matchsimulator.narration.ReferenceChronicle;
import org.tasktelemetry.matchsimulator.summary.MatchSummary;
import org.tasktelemetry.matchsimulator.summary.MatchSummaryCalculator;

class LiveQuickMatchTest {

    private static final MatchSide USER = MatchSide.HOME;
    private static final long FIRST_SEED = 1;
    private static final long SEEDS_TO_TRY = 600;

    private final LiveQuickMatch quick = LiveQuickMatch.standard();
    private final LiveMatch liveMatch = new LiveMatch(new MatchEngine(EngineConfig.defaults()));
    private final QuickStopDetector detector = new QuickStopDetector(QuickStopConfig.defaults(), USER);
    private final MatchSummaryCalculator calculator = MatchSummaryCalculator.withAnalysis();

    @ParameterizedTest
    @ValueSource(longs = {42, 7, 99, 2024})
    void continuingAtEveryStopPlaysTheSameMatchAsThePlainOne(long seed) {
        PreparedMatch plain = freshMatch();
        RecordingObserver observer = new RecordingObserver();
        List<MatchEvent> events = liveMatch.play(plain, seed, observer);
        MatchSummary expected = calculator.summarize(events, plain.home(), plain.away());
        PreparedMatch prepared = freshMatch();
        RecordingQuickListener listener = new RecordingQuickListener();
        QuickMatchView view = quick.createView(prepared, USER, () -> false, listener);

        MatchSummary summary = quick.play(prepared, seed, view);

        assertThat(summary).isEqualTo(expected);
        assertThat(listener.stopReasons()).isNotEmpty().isEqualTo(stopReasonsOf(observer.deliveries()));
        assertThat(listener.stops()).allSatisfy(stop -> assertThat(stop.lines()).isNotEmpty());
        assertThat(listener.chronicles()).hasSize(countClosingDeliveriesWithAStoppingEvent(observer.deliveries()));
        assertThat(listener.calls()).last().isEqualTo(RecordingQuickListener.FINISHED);
        assertThat(listener.finishedCount()).isEqualTo(1);
    }

    @Test
    void aKnockoutMatchDecidedByAShootoutIsTheSameAsThePlainOneAndTheShootoutDoesNotStop() {
        long seed = findSeedOfAKnockoutDecidedByAShootout();
        PreparedMatch plain = freshMatch();
        RecordingObserver observer = new RecordingObserver();
        List<MatchEvent> events = liveMatch.playKnockout(plain, seed, observer);
        MatchSummary expected = calculator.summarizeKnockout(events, plain.home(), plain.away());
        PreparedMatch prepared = freshMatch();
        RecordingQuickListener listener = new RecordingQuickListener();
        QuickMatchView view = quick.createView(prepared, USER, () -> false, listener);

        MatchSummary summary = quick.playKnockout(prepared, seed, view);

        assertThat(summary).isEqualTo(expected);
        assertThat(summary.knockoutOutcome()).isNotNull();
        assertThat(listener.stopReasons()).isEqualTo(stopReasonsOf(observer.deliveries()));
        assertThat(listener.finishedCount()).isEqualTo(1);
        assertThat(listener.shootoutSteps()).hasSize(countShootoutDeliveries(observer.deliveries()));
        assertThat(listener.shootoutSteps()).isNotEmpty().allSatisfy(step -> assertThat(step.lines()).isNotEmpty());
        assertThat(listener.calls()).containsSubsequence(RecordingQuickListener.SHOOTOUT_STEP,
                RecordingQuickListener.FINISHED);
    }

    @Test
    void anExceptionOfTheListenerRisesFromThePlay() {
        IllegalStateException failure = new IllegalStateException("listener failed");
        RecordingQuickListener failing = new RecordingQuickListener(new ArrayList<>(), stop -> failWith(failure));
        PreparedMatch prepared = freshMatch();
        QuickMatchView view = quick.createView(prepared, USER, () -> false, failing);

        assertThatThrownBy(() -> quick.play(prepared, ReferenceChronicle.SEED, view)).isSameAs(failure);
    }

    @Test
    void theUserSideTheDugoutRequestAndTheListenerMustNotBeNull() {
        PreparedMatch prepared = freshMatch();
        RecordingQuickListener listener = new RecordingQuickListener();

        assertThatThrownBy(() -> quick.createView(prepared, null, () -> false, listener))
                .isInstanceOf(NullPointerException.class)
                .hasMessageContaining("user side");
        assertThatThrownBy(() -> quick.createView(prepared, USER, null, listener))
                .isInstanceOf(NullPointerException.class)
                .hasMessageContaining("dugout pending");
        assertThatThrownBy(() -> quick.createView(prepared, USER, () -> false, null))
                .isInstanceOf(NullPointerException.class)
                .hasMessageContaining("listener");
    }

    private QuickDecision failWith(RuntimeException failure) {
        throw failure;
    }

    private PreparedMatch freshMatch() {
        return ReferenceChronicle.prepare(ReferenceChronicle.homeTeamFile(), ReferenceChronicle.awayTeamFile());
    }

    private long findSeedOfAKnockoutDecidedByAShootout() {
        for (long seed = FIRST_SEED; seed < FIRST_SEED + SEEDS_TO_TRY; seed++) {
            List<MatchEvent> events = liveMatch.playKnockout(freshMatch(), seed, new SilentObserver());
            if (hasAShootout(events)) {
                return seed;
            }
        }
        throw new AssertionError("no knockout match decided by a shootout in " + SEEDS_TO_TRY + " seeds");
    }

    private boolean hasAShootout(List<MatchEvent> events) {
        return events.stream()
                .anyMatch(event -> event.type() == EventType.SHOOTOUT_START);
    }

    private List<QuickStopReason> stopReasonsOf(List<List<MatchEvent>> deliveries) {
        List<QuickStopReason> reasons = new ArrayList<>();
        for (List<MatchEvent> delivery : deliveries) {
            detector.reasonOf(delivery).ifPresent(reasons::add);
        }
        return reasons;
    }

    private int countShootoutDeliveries(List<List<MatchEvent>> deliveries) {
        return (int) deliveries.stream()
                .filter(delivery -> delivery.stream().anyMatch(event -> event.type().isShootout()))
                .count();
    }

    private int countClosingDeliveriesWithAStoppingEvent(List<List<MatchEvent>> deliveries) {
        return (int) deliveries.stream()
                .filter(detector::hasStoppingEvent)
                .filter(delivery -> detector.reasonOf(delivery).isEmpty())
                .count();
    }

    private static final class RecordingObserver implements MatchObserver {

        private final List<List<MatchEvent>> deliveries = new ArrayList<>();

        @Override
        public void eventsHappened(List<MatchEvent> newEvents) {
            deliveries.add(newEvents);
        }

        @Override
        public void matchFinished() {
        }

        List<List<MatchEvent>> deliveries() {
            return deliveries;
        }
    }
}
