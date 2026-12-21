package org.tasktelemetry.matchsimulator.summary.analysis.moment;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.tasktelemetry.matchsimulator.engine.MatchEngine;
import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.config.EngineConfig;
import org.tasktelemetry.matchsimulator.engine.event.EventType;
import org.tasktelemetry.matchsimulator.engine.event.MatchEvent;
import org.tasktelemetry.matchsimulator.engine.pitch.ZoneRole;
import org.tasktelemetry.matchsimulator.engine.state.MatchPeriod;
import org.tasktelemetry.matchsimulator.engine.team.PlayStyle;
import org.tasktelemetry.matchsimulator.engine.team.Team;
import org.tasktelemetry.matchsimulator.live.LiveMatch;
import org.tasktelemetry.matchsimulator.live.MatchObserver;
import org.tasktelemetry.matchsimulator.live.PreparedMatch;
import org.tasktelemetry.matchsimulator.live.SilentObserver;
import org.tasktelemetry.matchsimulator.narration.ReferenceChronicle;
import org.tasktelemetry.matchsimulator.summary.analysis.AnalysisConfig;
import org.tasktelemetry.matchsimulator.summary.analysis.AnalysisTestEvents;

class MomentWatcherTest {

    private static final int DUEL_SECONDS = 10;
    private static final int MINUTE_SECONDS = 60;

    private final Team home = AnalysisTestEvents.team("H", PlayStyle.BALANCED);
    private final Team away = AnalysisTestEvents.team("A", PlayStyle.BALANCED);
    private final RecordingListener listener = new RecordingListener();
    private final MomentWatcher watcher = new MomentWatcher(home, away, MatchSide.HOME, AnalysisConfig.defaults(),
            MomentReaderTest.testConfig(), listener);

    @Test
    void theFirstCheckHappensAtTheMinimumPlayedMinutesEvenIfTheDominanceStartedEarlier() {
        deliver(14, this::midfieldDominatedByAwayMinute);

        assertThat(listener.calls()).isEmpty();

        deliver(1, this::midfieldDominatedByAwayMinute);

        assertThat(listener.calls()).containsExactly("raised MIDFIELD at 15");
    }

    @Test
    void afterTheFirstCheckTheMomentIsReadOnlyEveryCheckInterval() {
        deliver(15, this::quietMinute);
        deliver(4, this::midfieldDominatedByAwayMinute);

        assertThat(listener.calls()).isEmpty();

        deliver(1, this::midfieldDominatedByAwayMinute);

        assertThat(listener.calls()).containsExactly("raised MIDFIELD at 20");
    }

    @Test
    void aSignalIsRaisedOnceAndClearedWhenTheKindIsNoLongerCritical() {
        deliver(15, this::midfieldDominatedByAwayMinute);
        deliver(15, this::quietMinute);

        assertThat(listener.calls()).containsExactly("raised MIDFIELD at 15", "cleared");
    }

    @Test
    void theGateReceivesAllTheFindingsSoTheFourthKindCanStillBecomeASignal() {
        deliver(30, this::awayDominatesEverywhereMinute);

        assertThat(listener.calls()).containsExactly("raised CHANCES at 15", "raised MIDFIELD at 20",
                "raised ATTACK at 25", "raised DEFENCE at 30");
    }

    @ParameterizedTest(name = "{0}: reading of the pause is {2}")
    @MethodSource("pauses")
    void thePauseReadsTheFirstHalfOnlyBetweenTheWhistleAndTheRestart(String description,
            List<EventType> deliveredAfterwards, ReadingScope expectedScope) {
        deliver(1, this::quietMinute);
        List<MatchEvent> batch = deliveredAfterwards.stream()
                .map(type -> MomentReaderTest.marker(type, MatchPeriod.FIRST_HALF))
                .toList();
        watcher.eventsSeen(batch);

        MomentReading reading = watcher.readingForPause();

        assertThat(reading.scope()).isEqualTo(expectedScope);
    }

    @Test
    void thePauseSwitchesOffTheLitSignalOnlyOnce() {
        deliver(15, this::midfieldDominatedByAwayMinute);

        watcher.readingForPause();
        watcher.readingForPause();

        assertThat(listener.calls()).containsExactly("raised MIDFIELD at 15", "cleared");
    }

    @Test
    void aPlayedMatchObservedTwiceGivesTheSameReadingsAndSignalsAndTheMatchIsUnchanged() {
        WatchedMatch first = playWatchedMatch();
        WatchedMatch second = playWatchedMatch();
        List<MatchEvent> unobservedEvents = playUnobservedMatch();

        assertThat(first.pauseReadings()).isNotEmpty();
        assertThat(second).isEqualTo(first);
        assertThat(first.events()).isEqualTo(unobservedEvents);
    }

    static Stream<Arguments> pauses() {
        List<EventType> whistleAndRecoveries = List.of(EventType.FIRST_HALF_END, EventType.PLAYER_RECOVERED,
                EventType.PLAYER_RECOVERED);
        List<EventType> restartedSecondHalf = List.of(EventType.FIRST_HALF_END, EventType.PLAYER_RECOVERED,
                EventType.SECOND_HALF_START);
        return Stream.of(
                Arguments.of("no whistle", List.of(), ReadingScope.RECENT),
                Arguments.of("whistle followed by recoveries of zero duration", whistleAndRecoveries,
                        ReadingScope.FIRST_HALF),
                Arguments.of("second half already restarted", restartedSecondHalf, ReadingScope.RECENT));
    }

    private void deliver(int minutes, Supplier<List<MatchEvent>> minuteOfPlay) {
        for (int minute = 0; minute < minutes; minute++) {
            List<MatchEvent> events = minuteOfPlay.get();
            watcher.eventsSeen(events);
        }
    }

    private List<MatchEvent> quietMinute() {
        return new AnalysisTestEvents().elapse(MINUTE_SECONDS).list();
    }

    private List<MatchEvent> midfieldDominatedByAwayMinute() {
        AnalysisTestEvents minute = new AnalysisTestEvents();
        for (int duel = 0; duel < MINUTE_SECONDS / DUEL_SECONDS; duel++) {
            minute.duel(EventType.PASS_COMPLETED, MatchSide.AWAY, ZoneRole.MIDFIELD, DUEL_SECONDS);
        }
        return minute.list();
    }

    private List<MatchEvent> awayDominatesEverywhereMinute() {
        AnalysisTestEvents minute = new AnalysisTestEvents();
        for (int round = 0; round < 2; round++) {
            minute.duel(EventType.PASS_COMPLETED, MatchSide.AWAY, ZoneRole.MIDFIELD, DUEL_SECONDS);
            minute.duel(EventType.PASS_COMPLETED, MatchSide.AWAY, ZoneRole.DEFENCE, DUEL_SECONDS);
            minute.duel(EventType.PASS_COMPLETED, MatchSide.AWAY, ZoneRole.ATTACKING_THIRD, DUEL_SECONDS);
        }
        minute.shot(MatchSide.AWAY, 0.5);
        return minute.list();
    }

    private WatchedMatch playWatchedMatch() {
        PreparedMatch match = freshMatch();
        Team matchHome = match.home();
        Team matchAway = match.away();
        RecordingListener matchListener = new RecordingListener();
        MomentWatcher matchWatcher = new MomentWatcher(matchHome, matchAway, MatchSide.HOME,
                AnalysisConfig.defaults(), MomentReadingConfig.defaults(), matchListener);
        PauseReadingObserver observer = new PauseReadingObserver(matchWatcher);
        List<MatchEvent> events = liveMatch().play(match, ReferenceChronicle.SEED, observer);
        return new WatchedMatch(events, matchListener.calls(), observer.pauseReadings());
    }

    private List<MatchEvent> playUnobservedMatch() {
        PreparedMatch match = freshMatch();
        return liveMatch().play(match, ReferenceChronicle.SEED, new SilentObserver());
    }

    private PreparedMatch freshMatch() {
        return ReferenceChronicle.prepare(ReferenceChronicle.homeTeamFile(), ReferenceChronicle.awayTeamFile());
    }

    private LiveMatch liveMatch() {
        return new LiveMatch(new MatchEngine(EngineConfig.defaults()));
    }

    private record WatchedMatch(List<MatchEvent> events, List<String> signals, List<MomentReading> pauseReadings) {
    }

    private static final class RecordingListener implements BenchSignalListener {

        private final List<String> calls = new ArrayList<>();

        @Override
        public void signalRaised(BenchSignal signal) {
            calls.add("raised " + signal.kind() + " at " + signal.raisedAtMinute());
        }

        @Override
        public void signalCleared() {
            calls.add("cleared");
        }

        List<String> calls() {
            return List.copyOf(calls);
        }
    }

    private static final class PauseReadingObserver implements MatchObserver {

        private final MomentWatcher watcher;
        private final List<MomentReading> pauseReadings = new ArrayList<>();

        PauseReadingObserver(MomentWatcher watcher) {
            this.watcher = watcher;
        }

        @Override
        public void eventsHappened(List<MatchEvent> newEvents) {
            watcher.eventsSeen(newEvents);
            boolean isHalfTime = newEvents.stream()
                    .anyMatch(event -> event.type() == EventType.FIRST_HALF_END);
            if (isHalfTime) {
                MomentReading reading = watcher.readingForPause();
                pauseReadings.add(reading);
            }
        }

        @Override
        public void matchFinished() {
        }

        List<MomentReading> pauseReadings() {
            return List.copyOf(pauseReadings);
        }
    }
}
