package org.tasktelemetry.matchsimulator.narration.topview;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

import org.tasktelemetry.matchsimulator.engine.event.EventType;
import org.tasktelemetry.matchsimulator.engine.event.MatchEvent;
import org.tasktelemetry.matchsimulator.engine.motion.MotionFrame;
import org.tasktelemetry.matchsimulator.engine.motion.MotionListener;
import org.tasktelemetry.matchsimulator.engine.state.Score;
import org.tasktelemetry.matchsimulator.live.MatchObserver;
import org.tasktelemetry.matchsimulator.narration.MatchSetups;
import org.tasktelemetry.matchsimulator.narration.NarrationContext;
import org.tasktelemetry.matchsimulator.narration.Narrator;
import org.tasktelemetry.matchsimulator.narration.PitchDrawing;
import org.tasktelemetry.matchsimulator.narration.PitchView;
import org.tasktelemetry.matchsimulator.narration.UserInjuryMarker;
import org.tasktelemetry.matchsimulator.narration.field.FullMatchView;
import org.tasktelemetry.matchsimulator.narration.field.GameFlow;

public final class TopViewNarrator implements MatchObserver, MotionListener {

    private final Wording wording;
    private final FullMatchView.Opening opening;
    private final Pauses pauses;
    private final TopViewListener listener;
    private final UserInjuryMarker injuryMarker;
    private final List<MotionFrame> pendingFrames = new ArrayList<>();
    private final List<MatchEvent> happenedEvents = new ArrayList<>();
    private Score score = Score.goalless();
    private MatchSetups setups;

    public TopViewNarrator(Wording wording, FullMatchView.Opening opening, Pauses pauses, TopViewListener listener,
            UserInjuryMarker injuryMarker) {
        this.wording = Objects.requireNonNull(wording, "wording must not be null");
        this.opening = Objects.requireNonNull(opening, "opening must not be null");
        this.pauses = Objects.requireNonNull(pauses, "pauses must not be null");
        this.listener = Objects.requireNonNull(listener, "listener must not be null");
        this.injuryMarker = Objects.requireNonNull(injuryMarker, "injury marker must not be null");
        this.setups = opening.setups();
    }

    @Override
    public void frameRecorded(MotionFrame frame) {
        pendingFrames.add(frame);
    }

    @Override
    public void eventsHappened(List<MatchEvent> newEvents) {
        if (newEvents.isEmpty()) {
            return;
        }
        remember(newEvents);
        MotionSegment segment = segmentOf(newEvents);
        discardFramesAlreadyInASegment();
        announce(segment);
    }

    @Override
    public void matchFinished() {
        listener.matchFinished();
    }

    public void catchUpForPause() {
        listener.matchPaused();
    }

    private void remember(List<MatchEvent> newEvents) {
        happenedEvents.addAll(newEvents);
    }

    private void discardFramesAlreadyInASegment() {
        pendingFrames.clear();
    }

    private void announce(MotionSegment segment) {
        listener.segmentReady(segment);
    }

    private MotionSegment segmentOf(List<MatchEvent> newEvents) {
        boolean somethingToTell = newEvents.stream()
                .anyMatch(this::isNarrated);
        return somethingToTell ? narratedSegment(newEvents) : silentSegment(newEvents);
    }

    private MotionSegment narratedSegment(List<MatchEvent> newEvents) {
        NarrationContext context = readContext();
        PitchView view = viewAfterTheLastOf(newEvents, context);
        keepScoreboard(view);
        List<String> lines = narrate(newEvents, context);
        Duration pause = pauseAfter(newEvents);
        return new MotionSegment(pendingFrames, view, lines, pause);
    }

    private NarrationContext readContext() {
        return new NarrationContext(happenedEvents, opening.teamNames(), opening.setups());
    }

    private PitchView viewAfterTheLastOf(List<MatchEvent> newEvents, NarrationContext context) {
        MatchEvent last = newEvents.getLast();
        return wording.pitchDrawing().view(last, last, context);
    }

    private void keepScoreboard(PitchView view) {
        score = view.score();
        setups = view.setups();
    }

    private MotionSegment silentSegment(List<MatchEvent> newEvents) {
        MatchEvent last = newEvents.getLast();
        PitchView view = wording.pitchDrawing().view(last, score, setups);
        List<String> noLines = List.of();
        return new MotionSegment(pendingFrames, view, noLines, Duration.ZERO);
    }

    private boolean isNarrated(MatchEvent event) {
        return GameFlow.of(event.type()) == GameFlow.STOPPED;
    }

    private List<String> narrate(List<MatchEvent> newEvents, NarrationContext context) {
        return newEvents.stream()
                .filter(this::isNarrated)
                .flatMap(event -> linesOf(event, context))
                .toList();
    }

    private Stream<String> linesOf(MatchEvent event, NarrationContext context) {
        Narrator narrator = wording.narrator();
        String narratedLine = narrator.narrateEventLine(event, context);
        String eventLine = injuryMarker.markedLine(event, narratedLine);
        Optional<String> contextLine = narrator.narrateGoalContextLine(event, context);
        Stream<String> eventLines = Stream.of(eventLine);
        Stream<String> contextLines = contextLine.stream();
        return Stream.concat(eventLines, contextLines);
    }

    private Duration pauseAfter(List<MatchEvent> newEvents) {
        Duration goalPause = hasGoal(newEvents) ? pauses.afterGoal() : Duration.ZERO;
        Duration injuryPause = hasUserInjury(newEvents) ? pauses.userInjury() : Duration.ZERO;
        Duration shootoutPause = hasShootoutStep(newEvents) ? pauses.shootoutStep() : Duration.ZERO;
        return goalPause.plus(injuryPause).plus(shootoutPause);
    }

    private boolean hasShootoutStep(List<MatchEvent> newEvents) {
        return newEvents.stream()
                .anyMatch(event -> event.type().isShootout());
    }

    private boolean hasGoal(List<MatchEvent> newEvents) {
        return newEvents.stream()
                .anyMatch(event -> event.type() == EventType.GOAL);
    }

    private boolean hasUserInjury(List<MatchEvent> newEvents) {
        Set<Integer> injuryGroup = injuryMarker.groupOrdersOf(happenedEvents);
        return newEvents.stream()
                .map(MatchEvent::order)
                .anyMatch(injuryGroup::contains);
    }

    public record Wording(Narrator narrator, PitchDrawing pitchDrawing) {

        public Wording {
            Objects.requireNonNull(narrator, "narrator must not be null");
            Objects.requireNonNull(pitchDrawing, "pitch drawing must not be null");
        }
    }

    public record Pauses(Duration afterGoal, Duration userInjury, Duration shootoutStep) {

        public Pauses {
            Objects.requireNonNull(afterGoal, "after goal pause must not be null");
            Objects.requireNonNull(userInjury, "user injury pause must not be null");
            Objects.requireNonNull(shootoutStep, "shootout step pause must not be null");
        }
    }
}
