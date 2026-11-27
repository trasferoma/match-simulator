package org.tasktelemetry.matchsimulator.narration.highlights;

import java.util.List;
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

public final class HighlightsNarrator {

    private static final String WORD_SEPARATOR = " ";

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
        Objects.requireNonNull(segments, "segments must not be null");
        Objects.requireNonNull(events, "events must not be null");
        Objects.requireNonNull(teamNames, "team names must not be null");
        Objects.requireNonNull(openingSetups, "opening setups must not be null");
        NarrationContext context = new NarrationContext(events, teamNames, openingSetups);
        return segments.stream()
                .map(segment -> narrateSegment(segment, context))
                .toList();
    }

    private NarratedSegment narrateSegment(HighlightSegment segment, NarrationContext context) {
        return switch (segment) {
            case HighlightSegment.Frame frame -> showFrame(frame.event(), context);
            case HighlightSegment.Stop stop -> tellStop(stop, context);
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
        MatchEvent positionEvent = findPositionEventOf(stop);
        PitchView view = viewAt(positionEvent, positionEvent, context);
        String fieldLine = drawFieldLine(view, context);
        List<NarratedLine> lines = stop.events().stream()
                .flatMap(event -> tellEvent(event, positionEvent, containsChance, context).stream())
                .toList();
        return new NarratedSegment.Stop(fieldLine, view, lines, containsChance);
    }

    private MatchEvent findPositionEventOf(HighlightSegment.Stop stop) {
        return stop.events().stream()
                .filter(event -> !event.type().describesPlayerState())
                .findFirst()
                .orElse(stop.firstEvent());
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
}
