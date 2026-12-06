package org.tasktelemetry.matchsimulator.narration.field;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;

import org.tasktelemetry.matchsimulator.engine.event.EventType;
import org.tasktelemetry.matchsimulator.engine.event.MatchEvent;
import org.tasktelemetry.matchsimulator.engine.state.Score;
import org.tasktelemetry.matchsimulator.live.MatchObserver;
import org.tasktelemetry.matchsimulator.narration.MatchSetups;
import org.tasktelemetry.matchsimulator.narration.NarrationContext;
import org.tasktelemetry.matchsimulator.narration.Narrator;
import org.tasktelemetry.matchsimulator.narration.PitchDrawing;
import org.tasktelemetry.matchsimulator.narration.PitchView;
import org.tasktelemetry.matchsimulator.narration.TeamNames;
import org.tasktelemetry.matchsimulator.narration.highlights.HighlightBeat;

public final class FullMatchView implements MatchObserver {

    private static final String WORD_SEPARATOR = " ";

    private final Narrator narrator;
    private final PitchDrawing pitchDrawing;
    private final PossessionWording possessionWording;
    private final Opening opening;
    private final Function<List<MatchEvent>, List<PitchScene>> scenesOf;
    private final Pace pace;
    private final FullMatchListener listener;
    private final List<MatchEvent> happenedEvents = new ArrayList<>();

    public FullMatchView(Wording wording, Opening opening, Function<List<MatchEvent>, List<PitchScene>> scenesOf,
            Pace pace, FullMatchListener listener) {
        Objects.requireNonNull(wording, "wording must not be null");
        this.narrator = wording.narrator();
        this.pitchDrawing = wording.pitchDrawing();
        this.possessionWording = wording.possessionWording();
        this.opening = Objects.requireNonNull(opening, "opening must not be null");
        this.scenesOf = Objects.requireNonNull(scenesOf, "scenes function must not be null");
        this.pace = Objects.requireNonNull(pace, "pace must not be null");
        this.listener = Objects.requireNonNull(listener, "listener must not be null");
    }

    @Override
    public void eventsHappened(List<MatchEvent> newEvents) {
        if (newEvents.isEmpty()) {
            return;
        }
        int firstNewIndex = countHappened();
        rememberHappened(newEvents);
        List<MatchEvent> eventsSoFar = findHappenedSoFar();
        List<PitchScene> scenes = findScenesOf(eventsSoFar);
        NarrationContext context = readContext(eventsSoFar);
        List<HighlightBeat> openingBeats = showStartingSceneOnTheFirstDelivery(firstNewIndex, scenes);
        List<HighlightBeat> eventBeats = animateEvents(newEvents, firstNewIndex, scenes, context);
        List<HighlightBeat> beats = joinInSequence(openingBeats, eventBeats);
        announceBeats(beats);
    }

    @Override
    public void matchFinished() {
        announceMatchFinished();
    }

    public void catchUpForPause() {
        announceMatchPaused();
    }

    private int countHappened() {
        return happenedEvents.size();
    }

    private void announceMatchFinished() {
        listener.matchFinished();
    }

    private void announceMatchPaused() {
        listener.matchPaused();
    }

    private void rememberHappened(List<MatchEvent> newEvents) {
        happenedEvents.addAll(newEvents);
    }

    private List<MatchEvent> findHappenedSoFar() {
        return List.copyOf(happenedEvents);
    }

    private List<PitchScene> findScenesOf(List<MatchEvent> eventsSoFar) {
        return scenesOf.apply(eventsSoFar);
    }

    private NarrationContext readContext(List<MatchEvent> eventsSoFar) {
        return new NarrationContext(eventsSoFar, opening.teamNames(), opening.setups());
    }

    private void announceBeats(List<HighlightBeat> beats) {
        listener.beatsReady(beats);
    }

    private List<HighlightBeat> joinInSequence(List<HighlightBeat> first, List<HighlightBeat> second) {
        List<HighlightBeat> beats = new ArrayList<>(first);
        beats.addAll(second);
        return List.copyOf(beats);
    }

    private List<HighlightBeat> showStartingSceneOnTheFirstDelivery(int firstNewIndex, List<PitchScene> scenes) {
        if (firstNewIndex > 0) {
            return List.of();
        }
        PitchScene startingScene = scenes.get(0);
        HighlightBeat fieldShown = new HighlightBeat.FieldShown(startingScene);
        return List.of(fieldShown);
    }

    private List<HighlightBeat> animateEvents(List<MatchEvent> newEvents, int firstNewIndex,
            List<PitchScene> scenes, NarrationContext context) {
        List<HighlightBeat> beats = new ArrayList<>();
        for (int offset = 0; offset < newEvents.size(); offset++) {
            MatchEvent event = newEvents.get(offset);
            int globalIndex = firstNewIndex + offset;
            PitchScene sceneAfter = scenes.get(globalIndex + 1);
            List<HighlightBeat> eventBeats = animateEvent(event, sceneAfter, context);
            beats.addAll(eventBeats);
        }
        return beats;
    }

    private List<HighlightBeat> animateEvent(MatchEvent event, PitchScene sceneAfter, NarrationContext context) {
        PitchView view = findViewAfter(event, context);
        String fieldLine = drawFieldLine(view);
        HighlightBeat eventShow = showEvent(event, fieldLine, view, sceneAfter, context);
        HighlightBeat move = moveTo(sceneAfter, event);
        List<HighlightBeat> afterTheMove = animateGoalAftermath(event, fieldLine, view, context);
        List<HighlightBeat> eventAndMove = List.of(eventShow, move);
        return joinInSequence(eventAndMove, afterTheMove);
    }

    private HighlightBeat showEvent(MatchEvent event, String fieldLine, PitchView view, PitchScene sceneAfter,
            NarrationContext context) {
        GameFlow flow = GameFlow.of(event.type());
        return switch (flow) {
            case ACTION -> showPossession(view, sceneAfter);
            case STOPPED -> showEventLine(event, fieldLine, view, context);
        };
    }

    private HighlightBeat showPossession(PitchView view, PitchScene sceneAfter) {
        String possession = possessionWording.describe(sceneAfter);
        return new HighlightBeat.Possession(view, possession);
    }

    private PitchView findViewAfter(MatchEvent event, NarrationContext context) {
        Score score = context.scoreAfter(event);
        MatchSetups setups = context.setupsAfter(event);
        return pitchDrawing.view(event, score, setups);
    }

    private String drawFieldLine(PitchView view) {
        String field = pitchDrawing.draw(view, opening.teamNames());
        String time = view.time().display();
        return field + WORD_SEPARATOR + time;
    }

    private HighlightBeat showEventLine(MatchEvent event, String fieldLine, PitchView view,
            NarrationContext context) {
        String eventLine = narrator.narrateEventLine(event, context);
        return new HighlightBeat.Show(fieldLine, view, eventLine);
    }

    private HighlightBeat moveTo(PitchScene sceneAfter, MatchEvent event) {
        Duration moveDuration = pace.fieldPace().fullMatchMoveOf(event.durationSeconds());
        return new HighlightBeat.FieldMove(sceneAfter, moveDuration);
    }

    private List<HighlightBeat> animateGoalAftermath(MatchEvent event, String fieldLine, PitchView view,
            NarrationContext context) {
        if (!isGoal(event)) {
            return List.of();
        }
        Optional<String> contextLine = narrator.narrateGoalContextLine(event, context);
        Optional<HighlightBeat> contextShow = contextLine.map(text -> new HighlightBeat.Show(fieldLine, view, text));
        HighlightBeat waitAfterGoal = new HighlightBeat.Wait(pace.afterGoalPause());
        List<HighlightBeat> beats = new ArrayList<>();
        contextShow.ifPresent(beats::add);
        beats.add(waitAfterGoal);
        return beats;
    }

    private boolean isGoal(MatchEvent event) {
        return event.type() == EventType.GOAL;
    }

    public record Wording(Narrator narrator, PitchDrawing pitchDrawing, PossessionWording possessionWording) {

        public Wording {
            Objects.requireNonNull(narrator, "narrator must not be null");
            Objects.requireNonNull(pitchDrawing, "pitch drawing must not be null");
            Objects.requireNonNull(possessionWording, "possession wording must not be null");
        }
    }

    public record Opening(TeamNames teamNames, MatchSetups setups) {

        public Opening {
            Objects.requireNonNull(teamNames, "team names must not be null");
            Objects.requireNonNull(setups, "opening setups must not be null");
        }
    }

    public record Pace(FieldPace fieldPace, Duration afterGoalPause) {

        public Pace {
            Objects.requireNonNull(fieldPace, "field pace must not be null");
            Objects.requireNonNull(afterGoalPause, "after goal pause must not be null");
            if (afterGoalPause.isNegative()) {
                throw new IllegalArgumentException(
                        "after goal pause must not be negative, was " + afterGoalPause.toMillis());
            }
        }
    }
}
