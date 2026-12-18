package org.tasktelemetry.matchsimulator.narration.field;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;

import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.event.EventType;
import org.tasktelemetry.matchsimulator.engine.event.MatchEvent;
import org.tasktelemetry.matchsimulator.live.MatchObserver;
import org.tasktelemetry.matchsimulator.message.UserMessages;
import org.tasktelemetry.matchsimulator.narration.MatchSetups;
import org.tasktelemetry.matchsimulator.narration.NarrationContext;
import org.tasktelemetry.matchsimulator.narration.Narrator;
import org.tasktelemetry.matchsimulator.narration.PitchDrawing;
import org.tasktelemetry.matchsimulator.narration.PitchView;
import org.tasktelemetry.matchsimulator.narration.TeamNames;
import org.tasktelemetry.matchsimulator.narration.UserInjuryMarker;
import org.tasktelemetry.matchsimulator.narration.highlights.HighlightBeat;

public final class FullMatchView implements MatchObserver {

    private static final String WORD_SEPARATOR = " ";
    private static final SetPiecePreparer NO_PREPARATIONS = SetPiecePreparer.none();

    private final Narrator narrator;
    private final PitchDrawing pitchDrawing;
    private final PossessionWording possessionWording;
    private final Opening opening;
    private final Function<List<MatchEvent>, List<PitchScene>> scenesOf;
    private final SetPiecePreparer preparer;
    private final Pace pace;
    private final FullMatchListener listener;
    private final UserInjuryMarker injuryMarker;
    private final List<MatchEvent> happenedEvents = new ArrayList<>();

    public FullMatchView(Wording wording, Opening opening, Function<List<MatchEvent>, List<PitchScene>> scenesOf,
            Pace pace, FullMatchListener listener) {
        this(wording, opening, scenesOf, pace, listener, markerWithoutUserSide());
    }

    public FullMatchView(Wording wording, Opening opening, Function<List<MatchEvent>, List<PitchScene>> scenesOf,
            Pace pace, FullMatchListener listener, UserInjuryMarker injuryMarker) {
        this(wording, opening, scenesOf, pace, listener, injuryMarker, NO_PREPARATIONS);
    }

    public FullMatchView(Wording wording, Opening opening, Function<List<MatchEvent>, List<PitchScene>> scenesOf,
            Pace pace, FullMatchListener listener, UserInjuryMarker injuryMarker, SetPiecePreparer preparer) {
        Objects.requireNonNull(wording, "wording must not be null");
        this.narrator = wording.narrator();
        this.pitchDrawing = wording.pitchDrawing();
        this.possessionWording = wording.possessionWording();
        this.opening = Objects.requireNonNull(opening, "opening must not be null");
        this.scenesOf = Objects.requireNonNull(scenesOf, "scenes function must not be null");
        this.preparer = Objects.requireNonNull(preparer, "set piece preparer must not be null");
        this.pace = Objects.requireNonNull(pace, "pace must not be null");
        this.listener = Objects.requireNonNull(listener, "listener must not be null");
        this.injuryMarker = Objects.requireNonNull(injuryMarker, "injury marker must not be null");
    }

    private static UserInjuryMarker markerWithoutUserSide() {
        Optional<MatchSide> noUserSide = Optional.empty();
        UserMessages messages = UserMessages.italian();
        return new UserInjuryMarker(noUserSide, messages);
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
        SetPiecePreparations preparations = findPreparationsOf(eventsSoFar, scenes);
        NarrationContext context = readContext(eventsSoFar);
        List<HighlightBeat> openingBeats = showStartingSceneOnTheFirstDelivery(firstNewIndex, scenes);
        Set<Integer> injuryGroup = findInjuryGroup(eventsSoFar);
        List<HighlightBeat> eventBeats = animateEvents(newEvents, firstNewIndex, scenes, preparations, context,
                injuryGroup);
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

    private SetPiecePreparations findPreparationsOf(List<MatchEvent> eventsSoFar, List<PitchScene> scenes) {
        return preparer.prepare(eventsSoFar, scenes);
    }

    private Set<Integer> findInjuryGroup(List<MatchEvent> eventsSoFar) {
        return injuryMarker.groupOrdersOf(eventsSoFar);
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
            List<PitchScene> scenes, SetPiecePreparations preparations, NarrationContext context,
            Set<Integer> injuryGroup) {
        List<HighlightBeat> beats = new ArrayList<>();
        for (int offset = 0; offset < newEvents.size(); offset++) {
            MatchEvent event = newEvents.get(offset);
            int globalIndex = firstNewIndex + offset;
            PitchScene sceneAfter = scenes.get(globalIndex + 1);
            boolean endsInjuryGroup = endsInjuryGroup(newEvents, offset, injuryGroup);
            List<HighlightBeat> eventBeats = animateEvent(event, sceneAfter, preparations, context,
                    endsInjuryGroup);
            beats.addAll(eventBeats);
        }
        return beats;
    }

    private boolean endsInjuryGroup(List<MatchEvent> newEvents, int offset, Set<Integer> injuryGroup) {
        MatchEvent event = newEvents.get(offset);
        boolean inGroup = injuryGroup.contains(event.order());
        int nextOffset = offset + 1;
        boolean hasNext = nextOffset < newEvents.size();
        if (!inGroup || !hasNext) {
            return inGroup;
        }
        MatchEvent nextEvent = newEvents.get(nextOffset);
        int nextOrder = nextEvent.order();
        return !injuryGroup.contains(nextOrder);
    }

    private List<HighlightBeat> animateEvent(MatchEvent event, PitchScene sceneAfter,
            SetPiecePreparations preparations, NarrationContext context, boolean endsInjuryGroup) {
        PitchView view = findViewAfter(event, context);
        String fieldLine = drawFieldLine(view);
        List<HighlightBeat> beforeTheEvent = animateSetPiecePreparation(event, preparations);
        HighlightBeat eventShow = showEvent(event, fieldLine, view, sceneAfter, context);
        HighlightBeat move = moveTo(sceneAfter, event);
        List<HighlightBeat> afterTheMove = animateGoalAftermath(event, fieldLine, view, context);
        List<HighlightBeat> afterTheInjuryGroup = waitAfterInjuryGroup(endsInjuryGroup);
        List<HighlightBeat> afterTheShootoutStep = waitAfterShootoutStep(event);
        List<HighlightBeat> eventAndMove = List.of(eventShow, move);
        List<HighlightBeat> preparedEvent = joinInSequence(beforeTheEvent, eventAndMove);
        List<HighlightBeat> eventAndAftermath = joinInSequence(preparedEvent, afterTheMove);
        List<HighlightBeat> withInjuryPause = joinInSequence(eventAndAftermath, afterTheInjuryGroup);
        return joinInSequence(withInjuryPause, afterTheShootoutStep);
    }

    private List<HighlightBeat> animateSetPiecePreparation(MatchEvent event, SetPiecePreparations preparations) {
        Optional<SetPiecePreparation> found = preparations.of(event);
        if (found.isEmpty()) {
            return List.of();
        }
        SetPiecePreparation preparation = found.get();
        PitchScene preparedScene = preparation.scene();
        FieldPace fieldPace = pace.fieldPace();
        if (!preparation.decisive()) {
            Duration quickMove = fieldPace.fullMatchMoveMinimum();
            HighlightBeat quickReposition = new HighlightBeat.FieldMove(preparedScene, quickMove);
            return List.of(quickReposition);
        }
        int eventSeconds = event.durationSeconds();
        Duration moveDuration = fieldPace.fullMatchMoveOf(eventSeconds);
        HighlightBeat moveToPosition = new HighlightBeat.FieldMove(preparedScene, moveDuration);
        Duration hold = pace.setPiecePause();
        HighlightBeat holdThePosition = new HighlightBeat.Wait(hold);
        return List.of(moveToPosition, holdThePosition);
    }

    private List<HighlightBeat> waitAfterInjuryGroup(boolean endsInjuryGroup) {
        if (!endsInjuryGroup) {
            return List.of();
        }
        Duration userInjuryPause = pace.userInjuryPause();
        HighlightBeat waitAfterInjury = new HighlightBeat.Wait(userInjuryPause);
        return List.of(waitAfterInjury);
    }

    private List<HighlightBeat> waitAfterShootoutStep(MatchEvent event) {
        if (!event.type().isShootout()) {
            return List.of();
        }
        Duration shootoutStepPause = pace.shootoutStepPause();
        HighlightBeat waitAfterStep = new HighlightBeat.Wait(shootoutStepPause);
        return List.of(waitAfterStep);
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
        return pitchDrawing.view(event, event, context);
    }

    private String drawFieldLine(PitchView view) {
        String field = pitchDrawing.draw(view, opening.teamNames());
        String time = view.time().display();
        return field + WORD_SEPARATOR + time;
    }

    private HighlightBeat showEventLine(MatchEvent event, String fieldLine, PitchView view,
            NarrationContext context) {
        String narratedLine = narrator.narrateEventLine(event, context);
        String eventLine = injuryMarker.markedLine(event, narratedLine);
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

    public record Pace(FieldPace fieldPace, Duration afterGoalPause, Duration userInjuryPause,
            Duration setPiecePause, Duration shootoutStepPause) {

        public Pace(FieldPace fieldPace, Duration afterGoalPause, Duration userInjuryPause,
                Duration setPiecePause) {
            this(fieldPace, afterGoalPause, userInjuryPause, setPiecePause, Duration.ZERO);
        }

        public Pace(FieldPace fieldPace, Duration afterGoalPause) {
            this(fieldPace, afterGoalPause, Duration.ZERO);
        }

        public Pace(FieldPace fieldPace, Duration afterGoalPause, Duration userInjuryPause) {
            this(fieldPace, afterGoalPause, userInjuryPause, Duration.ZERO);
        }

        public Pace {
            Objects.requireNonNull(fieldPace, "field pace must not be null");
            Objects.requireNonNull(afterGoalPause, "after goal pause must not be null");
            Objects.requireNonNull(userInjuryPause, "user injury pause must not be null");
            Objects.requireNonNull(setPiecePause, "set piece pause must not be null");
            Objects.requireNonNull(shootoutStepPause, "shootout step pause must not be null");
            if (afterGoalPause.isNegative()) {
                throw new IllegalArgumentException(
                        "after goal pause must not be negative, was " + afterGoalPause.toMillis());
            }
            if (userInjuryPause.isNegative()) {
                throw new IllegalArgumentException(
                        "user injury pause must not be negative, was " + userInjuryPause.toMillis());
            }
            if (setPiecePause.isNegative()) {
                throw new IllegalArgumentException(
                        "set piece pause must not be negative, was " + setPiecePause.toMillis());
            }
            if (shootoutStepPause.isNegative()) {
                throw new IllegalArgumentException(
                        "shootout step pause must not be negative, was " + shootoutStepPause.toMillis());
            }
        }
    }
}
