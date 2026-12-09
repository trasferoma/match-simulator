package org.tasktelemetry.matchsimulator.narration.highlights;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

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
import org.tasktelemetry.matchsimulator.narration.field.PitchScene;

public final class HighlightsNarrator {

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

    public List<NarratedSegment> narrate(List<HighlightSegment> segments, List<MatchEvent> events,
            TeamNames teamNames, MatchSetups openingSetups) {
        return narrate(segments, events, teamNames, openingSetups, NO_SCENES);
    }

    public List<NarratedSegment> narrate(List<HighlightSegment> segments, List<MatchEvent> events,
            TeamNames teamNames, MatchSetups openingSetups, List<PitchScene> scenes) {
        Objects.requireNonNull(segments, "segments must not be null");
        Objects.requireNonNull(events, "events must not be null");
        Objects.requireNonNull(teamNames, "team names must not be null");
        Objects.requireNonNull(openingSetups, "opening setups must not be null");
        Objects.requireNonNull(scenes, "scenes must not be null");
        NarrationContext context = new NarrationContext(events, teamNames, openingSetups);
        MatchScenes matchScenes = MatchScenes.of(events, scenes);
        return segments.stream()
                .map(segment -> narrateSegment(segment, context, matchScenes))
                .toList();
    }

    private NarratedSegment narrateSegment(HighlightSegment segment, NarrationContext context,
            MatchScenes scenes) {
        return switch (segment) {
            case HighlightSegment.Frame frame -> showFrame(frame.event(), context);
            case HighlightSegment.Stop stop -> tellStop(stop, context);
            case HighlightSegment.ReplayStop stop -> tellReplayStop(stop, context, scenes);
        };
    }

    private NarratedSegment showFrame(MatchEvent event, NarrationContext context) {
        PitchView view = viewAt(event, event, context);
        String frameLine = drawFieldLine(view, context);
        return new NarratedSegment.Frame(frameLine, view);
    }

    private PitchView viewAt(MatchEvent positionEvent, MatchEvent scoreEvent, NarrationContext context) {
        Score score = context.scoreAfter(scoreEvent);
        MatchSetups setups = context.setupsAfter(scoreEvent);
        return pitchDrawing.view(positionEvent, score, setups);
    }

    private String drawFieldLine(PitchView view, NarrationContext context) {
        String field = pitchDrawing.draw(view, context.teamNames());
        String time = view.time().display();
        return field + WORD_SEPARATOR + time;
    }

    private NarratedSegment tellStop(HighlightSegment.Stop stop, NarrationContext context) {
        boolean containsChance = stop.containsChance();
        MatchEvent positionEvent = findPositionEventOf(stop.events());
        PitchView view = viewAt(positionEvent, positionEvent, context);
        String fieldLine = drawFieldLine(view, context);
        List<NarratedLine> lines = tellEvents(stop.events(), positionEvent, containsChance, context);
        return new NarratedSegment.Stop(fieldLine, view, lines, containsChance);
    }

    private NarratedSegment tellReplayStop(HighlightSegment.ReplayStop stop, NarrationContext context,
            MatchScenes scenes) {
        MatchEvent positionEvent = findPositionEventOf(stop.events());
        PitchView view = viewAt(positionEvent, positionEvent, context);
        String fieldLine = drawFieldLine(view, context);
        List<MatchEvent> eventsBefore = stop.eventsBeforeReplay();
        List<MatchEvent> eventsAfter = stop.eventsAfterReplay();
        List<NarratedLine> linesBefore = tellEventsInTheirOriginalStops(eventsBefore, stop, context);
        PitchScene openingScene = findOpeningScene(stop, scenes);
        List<NarratedSegment.ReplayStep> steps = tellReplaySteps(stop, context, scenes);
        List<NarratedLine> linesAfter = tellEventsInTheirOriginalStops(eventsAfter, stop, context);
        return new NarratedSegment.ReplayStop(fieldLine, view, linesBefore, openingScene, steps, linesAfter);
    }

    private PitchScene findOpeningScene(HighlightSegment.ReplayStop stop, MatchScenes scenes) {
        MatchEvent firstReplayEvent = stop.replayEvents().get(0);
        return scenes.before(firstReplayEvent);
    }

    private List<NarratedSegment.ReplayStep> tellReplaySteps(HighlightSegment.ReplayStop stop,
            NarrationContext context, MatchScenes scenes) {
        return stop.replayEvents().stream()
                .map(event -> tellReplayStep(event, stop, context, scenes))
                .toList();
    }

    private List<NarratedLine> tellEventsInTheirOriginalStops(List<MatchEvent> events,
            HighlightSegment.ReplayStop stop, NarrationContext context) {
        return events.stream()
                .flatMap(event -> tellEventInItsOriginalStop(event, stop, context).stream())
                .toList();
    }

    private List<NarratedLine> tellEventInItsOriginalStop(MatchEvent event, HighlightSegment.ReplayStop stop,
            NarrationContext context) {
        Optional<HighlightSegment.Stop> original = stop.originalStopOf(event);
        if (original.isEmpty()) {
            MatchEvent stopPositionEvent = findPositionEventOf(stop.events());
            return tellEvent(event, stopPositionEvent, IN_A_CHANCE_STOP, context);
        }
        HighlightSegment.Stop originalStop = original.get();
        MatchEvent positionEvent = findPositionEventOf(originalStop.events());
        return tellEvent(event, positionEvent, originalStop.containsChance(), context);
    }

    private NarratedSegment.ReplayStep tellReplayStep(MatchEvent event, HighlightSegment.ReplayStop stop,
            NarrationContext context, MatchScenes scenes) {
        PitchScene sceneAfter = scenes.after(event);
        NarratedSegment.ReplayMovement movement = movementOf(event);
        List<NarratedLine> lines = stop.isSilent(event) ? List.of()
                : tellEvent(event, event, IN_A_CHANCE_STOP, context);
        return new NarratedSegment.ReplayStep(sceneAfter, movement, lines);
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
            boolean stopContainsChance, NarrationContext context) {
        return events.stream()
                .flatMap(event -> tellEvent(event, positionEvent, stopContainsChance, context).stream())
                .toList();
    }

    private List<NarratedLine> tellEvent(MatchEvent event, MatchEvent positionEvent, boolean stopContainsChance,
            NarrationContext context) {
        PitchView view = viewAt(positionEvent, event, context);
        String fieldLine = drawFieldLine(view, context);
        String text = narrator.narrateEventLine(event, context);
        LinePause pause = pauseOfEventLine(event, stopContainsChance);
        NarratedLine eventLine = new NarratedLine(text, pause, fieldLine, view);
        Optional<NarratedLine> contextLine = tellGoalContext(event, fieldLine, view, context);
        return contextLine
                .map(goalContext -> List.of(eventLine, goalContext))
                .orElse(List.of(eventLine));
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

    private record MatchScenes(Map<Integer, Integer> indexByOrder, List<PitchScene> scenes) {

        static MatchScenes of(List<MatchEvent> events, List<PitchScene> scenes) {
            if (scenes.isEmpty()) {
                return new MatchScenes(Map.of(), scenes);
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
            return new MatchScenes(indexByOrder, scenes);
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
