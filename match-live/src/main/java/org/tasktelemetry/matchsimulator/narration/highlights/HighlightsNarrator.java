package org.tasktelemetry.matchsimulator.narration.highlights;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.event.EventType;
import org.tasktelemetry.matchsimulator.engine.event.MatchEvent;
import org.tasktelemetry.matchsimulator.engine.state.Score;
import org.tasktelemetry.matchsimulator.message.UserMessages;
import org.tasktelemetry.matchsimulator.narration.MatchSetups;
import org.tasktelemetry.matchsimulator.narration.NarrationContext;
import org.tasktelemetry.matchsimulator.narration.Narrator;
import org.tasktelemetry.matchsimulator.narration.PitchDrawing;
import org.tasktelemetry.matchsimulator.narration.PitchView;
import org.tasktelemetry.matchsimulator.narration.TeamNames;
import org.tasktelemetry.matchsimulator.narration.UserInjuryMarker;
import org.tasktelemetry.matchsimulator.narration.field.PitchScene;
import org.tasktelemetry.matchsimulator.narration.field.SetPiecePreparation;
import org.tasktelemetry.matchsimulator.narration.field.SetPiecePreparations;

public final class HighlightsNarrator {

    static final UserInjuryMarker NO_USER_INJURY = unmarkedInjuries();

    private static final String WORD_SEPARATOR = " ";
    private static final List<PitchScene> NO_SCENES = List.of();
    private static final boolean IN_A_CHANCE_STOP = true;

    private final Narrator narrator;
    private final PitchDrawing pitchDrawing;

    public HighlightsNarrator(Narrator narrator, PitchDrawing pitchDrawing) {
        this.narrator = narrator;
        this.pitchDrawing = pitchDrawing;
    }

    public static HighlightsNarrator italian() {
        Narrator narrator = Narrator.italian();
        UserMessages messages = UserMessages.italian();
        PitchDrawing pitchDrawing = new PitchDrawing(messages);
        return new HighlightsNarrator(narrator, pitchDrawing);
    }

    private static UserInjuryMarker unmarkedInjuries() {
        Optional<MatchSide> noUserSide = Optional.empty();
        Map<String, String> noTexts = Map.of();
        UserMessages messages = new UserMessages(noTexts);
        return new UserInjuryMarker(noUserSide, messages);
    }

    public List<NarratedSegment> narrate(List<HighlightSegment> segments, List<MatchEvent> events,
            TeamNames teamNames, MatchSetups openingSetups) {
        return narrate(segments, events, teamNames, openingSetups, NO_SCENES);
    }

    public List<NarratedSegment> narrate(List<HighlightSegment> segments, List<MatchEvent> events,
            TeamNames teamNames, MatchSetups openingSetups, List<PitchScene> scenes) {
        return narrate(segments, events, teamNames, openingSetups, scenes, NO_USER_INJURY);
    }

    public List<NarratedSegment> narrate(List<HighlightSegment> segments, List<MatchEvent> events,
            TeamNames teamNames, MatchSetups openingSetups, List<PitchScene> scenes, UserInjuryMarker injuryMarker) {
        SetPiecePreparations noPreparations = SetPiecePreparations.none();
        return narrate(segments, events, teamNames, openingSetups, scenes, injuryMarker, noPreparations);
    }

    public List<NarratedSegment> narrate(List<HighlightSegment> segments, List<MatchEvent> events,
            TeamNames teamNames, MatchSetups openingSetups, List<PitchScene> scenes, UserInjuryMarker injuryMarker,
            SetPiecePreparations preparations) {
        Objects.requireNonNull(segments, "segments must not be null");
        Objects.requireNonNull(events, "events must not be null");
        Objects.requireNonNull(teamNames, "team names must not be null");
        Objects.requireNonNull(openingSetups, "opening setups must not be null");
        Objects.requireNonNull(scenes, "scenes must not be null");
        Objects.requireNonNull(injuryMarker, "injury marker must not be null");
        Objects.requireNonNull(preparations, "set piece preparations must not be null");
        NarrationContext context = new NarrationContext(events, teamNames, openingSetups);
        MatchScenes matchScenes = MatchScenes.of(events, scenes, preparations);
        Set<Integer> injuryGroupOrders = injuryMarker.groupOrdersOf(events);
        MatchNarration narration = new MatchNarration(context, injuryMarker, injuryGroupOrders);
        return segments.stream()
                .map(segment -> narrateSegment(segment, narration, matchScenes))
                .toList();
    }

    private NarratedSegment narrateSegment(HighlightSegment segment, MatchNarration narration,
            MatchScenes scenes) {
        return switch (segment) {
            case HighlightSegment.Frame frame -> showFrame(frame.event(), narration.context());
            case HighlightSegment.Stop stop -> tellStop(stop, narration);
            case HighlightSegment.ReplayStop stop -> tellReplayStop(stop, narration, scenes);
        };
    }

    private NarratedSegment showFrame(MatchEvent event, NarrationContext context) {
        PitchView view = viewAt(event, event, context);
        String frameLine = drawFieldLine(view, context);
        return new NarratedSegment.Frame(frameLine, view);
    }

    private PitchView viewAt(MatchEvent positionEvent, MatchEvent scoreEvent, NarrationContext context) {
        return pitchDrawing.view(positionEvent, scoreEvent, context);
    }

    private String drawFieldLine(PitchView view, NarrationContext context) {
        String field = pitchDrawing.draw(view, context.teamNames());
        String time = view.time().display();
        return field + WORD_SEPARATOR + time;
    }

    private NarratedSegment tellStop(HighlightSegment.Stop stop, MatchNarration narration) {
        NarrationContext context = narration.context();
        boolean containsChance = stop.containsChance();
        MatchEvent positionEvent = findPositionEventOf(stop.events());
        PitchView view = viewAt(positionEvent, positionEvent, context);
        String fieldLine = drawFieldLine(view, context);
        List<NarratedLine> lines = tellEvents(stop.events(), positionEvent, containsChance, narration);
        return new NarratedSegment.Stop(fieldLine, view, lines, containsChance);
    }

    private NarratedSegment tellReplayStop(HighlightSegment.ReplayStop stop, MatchNarration narration,
            MatchScenes scenes) {
        NarrationContext context = narration.context();
        MatchEvent positionEvent = findPositionEventOf(stop.events());
        PitchView view = viewAt(positionEvent, positionEvent, context);
        String fieldLine = drawFieldLine(view, context);
        List<MatchEvent> eventsBefore = stop.eventsBeforeReplay();
        List<MatchEvent> eventsAfter = stop.eventsAfterReplay();
        List<NarratedLine> linesBefore = tellEventsInTheirOriginalStops(eventsBefore, stop, narration);
        PitchScene openingScene = findOpeningScene(stop, scenes);
        List<NarratedSegment.ReplayStep> steps = tellReplaySteps(stop, narration, scenes);
        List<NarratedLine> linesAfter = tellEventsInTheirOriginalStops(eventsAfter, stop, narration);
        return new NarratedSegment.ReplayStop(fieldLine, view, linesBefore, openingScene, steps, linesAfter);
    }

    private PitchScene findOpeningScene(HighlightSegment.ReplayStop stop, MatchScenes scenes) {
        MatchEvent firstReplayEvent = stop.replayEvents().get(0);
        return scenes.before(firstReplayEvent);
    }

    private List<NarratedSegment.ReplayStep> tellReplaySteps(HighlightSegment.ReplayStop stop,
            MatchNarration narration, MatchScenes scenes) {
        return stop.replayEvents().stream()
                .map(event -> tellReplayStep(event, stop, narration, scenes))
                .toList();
    }

    private List<NarratedLine> tellEventsInTheirOriginalStops(List<MatchEvent> events,
            HighlightSegment.ReplayStop stop, MatchNarration narration) {
        return events.stream()
                .flatMap(event -> tellEventInItsOriginalStop(event, stop, narration).stream())
                .toList();
    }

    private List<NarratedLine> tellEventInItsOriginalStop(MatchEvent event, HighlightSegment.ReplayStop stop,
            MatchNarration narration) {
        Optional<HighlightSegment.Stop> original = stop.originalStopOf(event);
        if (original.isEmpty()) {
            MatchEvent stopPositionEvent = findPositionEventOf(stop.events());
            return tellEvent(event, stopPositionEvent, IN_A_CHANCE_STOP, narration);
        }
        HighlightSegment.Stop originalStop = original.get();
        MatchEvent positionEvent = findPositionEventOf(originalStop.events());
        return tellEvent(event, positionEvent, originalStop.containsChance(), narration);
    }

    private NarratedSegment.ReplayStep tellReplayStep(MatchEvent event, HighlightSegment.ReplayStop stop,
            MatchNarration narration, MatchScenes scenes) {
        PitchScene sceneAfter = scenes.after(event);
        NarratedSegment.ReplayMovement movement = movementOf(event);
        SetPiecePreparation preparation = scenes.preparationBefore(event);
        if (stop.isSilent(event)) {
            List<NarratedLine> noLines = List.of();
            return new NarratedSegment.ReplayStep(sceneAfter, movement, noLines, null, preparation);
        }
        NarrationContext context = narration.context();
        PitchView viewAfter = viewAt(event, event, context);
        PitchView viewShown = event.type() == EventType.GOAL ? viewBeforeGoal(event, context) : viewAfter;
        List<NarratedLine> lines = tellEventShowing(event, viewShown, viewAfter, IN_A_CHANCE_STOP, narration);
        if (event.type() != EventType.GOAL) {
            return new NarratedSegment.ReplayStep(sceneAfter, movement, lines, null, preparation);
        }
        NarratedSegment.ScoreUpdate scoreUpdate = scoreUpdateOf(viewAfter, context);
        return new NarratedSegment.ReplayStep(sceneAfter, movement, lines, scoreUpdate, preparation);
    }

    private PitchView viewBeforeGoal(MatchEvent goal, NarrationContext context) {
        Score scoreBefore = context.scoreBefore(goal);
        MatchSetups setups = context.setupsAfter(goal);
        return pitchDrawing.view(goal, scoreBefore, setups);
    }

    private NarratedSegment.ScoreUpdate scoreUpdateOf(PitchView viewAfter, NarrationContext context) {
        String fieldLine = drawFieldLine(viewAfter, context);
        return new NarratedSegment.ScoreUpdate(fieldLine, viewAfter);
    }

    private NarratedSegment.ReplayMovement movementOf(MatchEvent event) {
        return switch (event.type()) {
            case YELLOW_CARD, SECOND_YELLOW_CARD, RED_CARD, INJURY, SUBSTITUTION, STYLE_CHANGED, PLAYER_MOVED,
                    PLAYER_TIRED, PLAYER_RECOVERED, STOPPAGE_ANNOUNCED, FIRST_HALF_END,
                    REGULATION_TIME_END, EXTRA_TIME_FIRST_HALF_END, EXTRA_TIME_END, SHOOTOUT_START, SHOOTOUT_KICK,
                    MATCH_END, MATCH_SUSPENDED -> NarratedSegment.ReplayMovement.INSTANT;
            default -> NarratedSegment.ReplayMovement.PACED;
        };
    }

    private MatchEvent findPositionEventOf(List<MatchEvent> stopEvents) {
        return stopEvents.stream()
                .filter(event -> !event.type().describesPlayerState())
                .findFirst()
                .orElse(stopEvents.get(0));
    }

    private List<NarratedLine> tellEvents(List<MatchEvent> events, MatchEvent positionEvent,
            boolean stopContainsChance, MatchNarration narration) {
        return events.stream()
                .flatMap(event -> tellEvent(event, positionEvent, stopContainsChance, narration).stream())
                .toList();
    }

    private List<NarratedLine> tellEvent(MatchEvent event, MatchEvent positionEvent, boolean stopContainsChance,
            MatchNarration narration) {
        NarrationContext context = narration.context();
        PitchView view = viewAt(positionEvent, event, context);
        return tellEventShowing(event, view, view, stopContainsChance, narration);
    }

    private List<NarratedLine> tellEventShowing(MatchEvent event, PitchView eventView, PitchView contextView,
            boolean stopContainsChance, MatchNarration narration) {
        NarrationContext context = narration.context();
        String eventFieldLine = drawFieldLine(eventView, context);
        String contextFieldLine = drawFieldLine(contextView, context);
        String text = narrator.narrateEventLine(event, context);
        String markedText = narration.markedLine(event, text);
        LinePause pause = pauseOfEventLine(event, stopContainsChance);
        boolean userInjuryGroup = narration.isInInjuryGroup(event);
        NarratedLine eventLine = new NarratedLine(markedText, pause, eventFieldLine, eventView, userInjuryGroup);
        Optional<NarratedLine> contextLine = tellGoalContext(event, contextFieldLine, contextView, context);
        return contextLine
                .map(goalContext -> List.of(eventLine, goalContext))
                .orElse(List.of(eventLine));
    }

    private record MatchNarration(NarrationContext context, UserInjuryMarker injuryMarker,
            Set<Integer> injuryGroupOrders) {

        String markedLine(MatchEvent event, String text) {
            return injuryMarker.markedLine(event, text);
        }

        boolean isInInjuryGroup(MatchEvent event) {
            return injuryGroupOrders.contains(event.order());
        }
    }

    private Optional<NarratedLine> tellGoalContext(MatchEvent event, String fieldLine, PitchView view,
            NarrationContext context) {
        Optional<String> text = narrator.narrateGoalContextLine(event, context);
        return text.map(contextText -> new NarratedLine(contextText, LinePause.GOAL_CONTEXT_LINE, fieldLine, view));
    }

    private LinePause pauseOfEventLine(MatchEvent event, boolean stopContainsChance) {
        if (event.type() == EventType.GOAL) {
            return LinePause.GOAL_LINE;
        }
        return stopContainsChance ? LinePause.CHANCE_LINE : LinePause.EVENT_LINE;
    }

    private record MatchScenes(Map<Integer, Integer> indexByOrder, List<PitchScene> scenes,
            SetPiecePreparations preparations) {

        static MatchScenes of(List<MatchEvent> events, List<PitchScene> scenes, SetPiecePreparations preparations) {
            if (scenes.isEmpty()) {
                Map<Integer, Integer> noIndexes = Map.of();
                SetPiecePreparations noPreparations = SetPiecePreparations.none();
                return new MatchScenes(noIndexes, scenes, noPreparations);
            }
            int expectedScenes = events.size() + 1;
            if (scenes.size() != expectedScenes) {
                throw new IllegalArgumentException("the scenes must be one before the first event and one after "
                        + "each of the " + events.size() + " events, was " + scenes.size());
            }
            Map<Integer, Integer> indexByOrder = new HashMap<>();
            for (int index = 0; index < events.size(); index++) {
                int order = events.get(index).order();
                indexByOrder.put(order, index);
            }
            return new MatchScenes(indexByOrder, scenes, preparations);
        }

        SetPiecePreparation preparationBefore(MatchEvent event) {
            return preparations.of(event).orElse(null);
        }

        PitchScene before(MatchEvent event) {
            int index = globalIndexOf(event);
            return scenes.get(index);
        }

        PitchScene after(MatchEvent event) {
            int indexAfter = globalIndexOf(event) + 1;
            return scenes.get(indexAfter);
        }

        private int globalIndexOf(MatchEvent event) {
            Integer index = indexByOrder.get(event.order());
            if (index == null) {
                throw new IllegalArgumentException(
                        "a replay needs the scenes of the whole match and the event among its events: " + event);
            }
            return index;
        }
    }
}
