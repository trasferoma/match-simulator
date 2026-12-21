package org.tasktelemetry.matchsimulator.summary.analysis.moment;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.event.EventType;
import org.tasktelemetry.matchsimulator.engine.event.MatchEvent;
import org.tasktelemetry.matchsimulator.engine.team.Team;
import org.tasktelemetry.matchsimulator.summary.analysis.AnalysisConfig;
import org.tasktelemetry.matchsimulator.summary.analysis.moment.BenchSignalGate.GateChange;

public final class MomentWatcher {

    private final MatchSide viewpoint;
    private final MomentReader reader;
    private final BenchSignalGate gate;
    private final BenchSignalListener listener;
    private final int checkEveryMinutes;
    private final List<MatchEvent> receivedEvents = new ArrayList<>();
    private int playedSeconds;
    private int nextCheckMinute;

    public MomentWatcher(Team home, Team away, MatchSide viewpoint, AnalysisConfig analysis,
            MomentReadingConfig reading, BenchSignalListener listener) {
        this.viewpoint = viewpoint;
        this.reader = new MomentReader(home, away, analysis, reading);
        this.gate = new BenchSignalGate(viewpoint, reading);
        this.listener = Objects.requireNonNull(listener, "listener must not be null");
        this.checkEveryMinutes = reading.checkEveryMinutes();
        this.nextCheckMinute = reading.minimumPlayedMinutes();
    }

    public void eventsSeen(List<MatchEvent> newEvents) {
        Objects.requireNonNull(newEvents, "events must not be null");
        rememberEvents(newEvents);
        int playedMinute = MomentReader.minutesOf(playedSeconds);
        if (playedMinute < nextCheckMinute) {
            return;
        }
        scheduleNextCheckAfter(playedMinute);
        GateChange change = checkTheMoment(playedMinute);
        tellTheListener(change);
    }

    public MomentReading readingForPause() {
        ReadingScope scope = scopeOfThePause();
        MomentReading reading = reader.read(receivedEvents, viewpoint, scope);
        switchOffTheSignal();
        return reading;
    }

    private void rememberEvents(List<MatchEvent> newEvents) {
        receivedEvents.addAll(newEvents);
        playedSeconds += MomentReader.playedSecondsOf(newEvents);
    }

    private void scheduleNextCheckAfter(int playedMinute) {
        nextCheckMinute = playedMinute + checkEveryMinutes;
    }

    private GateChange checkTheMoment(int playedMinute) {
        MomentReading recentReading = reader.read(receivedEvents, viewpoint, ReadingScope.RECENT);
        return gate.consider(recentReading.allFindings(), playedMinute);
    }

    private void tellTheListener(GateChange change) {
        change.raised().ifPresent(listener::signalRaised);
        if (change.cleared()) {
            listener.signalCleared();
        }
    }

    private ReadingScope scopeOfThePause() {
        if (isFirstHalfEndedWithoutSecondHalfStarted()) {
            return ReadingScope.FIRST_HALF;
        }
        return ReadingScope.RECENT;
    }

    private boolean isFirstHalfEndedWithoutSecondHalfStarted() {
        boolean hasFirstHalfEnded = containsEventOfType(EventType.FIRST_HALF_END);
        boolean hasSecondHalfStarted = containsEventOfType(EventType.SECOND_HALF_START);
        return hasFirstHalfEnded && !hasSecondHalfStarted;
    }

    private boolean containsEventOfType(EventType type) {
        return receivedEvents.stream()
                .anyMatch(event -> event.type() == type);
    }

    private void switchOffTheSignal() {
        boolean wasLit = gate.benchOpened();
        if (wasLit) {
            listener.signalCleared();
        }
    }
}
