package org.tasktelemetry.matchsimulator.narration.highlights;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

import org.tasktelemetry.matchsimulator.engine.event.MatchEvent;

public sealed interface HighlightSegment {

    List<MatchEvent> events();

    record Frame(MatchEvent event) implements HighlightSegment {

        public Frame {
            Objects.requireNonNull(event, "frame event must not be null");
        }

        @Override
        public List<MatchEvent> events() {
            return List.of(event);
        }
    }

    record Stop(List<MatchEvent> events, boolean containsChance) implements HighlightSegment {

        public Stop {
            Objects.requireNonNull(events, "stop events must not be null");
            if (events.isEmpty()) {
                throw new IllegalArgumentException("a stop needs at least one event");
            }
            events = List.copyOf(events);
        }

        public MatchEvent firstEvent() {
            return events.get(0);
        }
    }

    record ReplayStop(List<MatchEvent> events, List<MatchEvent> silentEvents, int replayStart, int replayEnd,
            List<HighlightSegment> replacedSegments) implements HighlightSegment {

        private static final List<HighlightSegment> NO_REPLACED_SEGMENTS = List.of();

        public ReplayStop(List<MatchEvent> events, List<MatchEvent> silentEvents, int replayStart, int replayEnd) {
            this(events, silentEvents, replayStart, replayEnd, NO_REPLACED_SEGMENTS);
        }

        public ReplayStop {
            Objects.requireNonNull(replacedSegments, "replay stop replaced segments must not be null");
            Objects.requireNonNull(events, "replay stop events must not be null");
            Objects.requireNonNull(silentEvents, "replay stop silent events must not be null");
            if (events.isEmpty()) {
                throw new IllegalArgumentException("a replay stop needs at least one event");
            }
            boolean replayIsInsideTheEvents = replayStart >= 0 && replayStart <= replayEnd
                    && replayEnd < events.size();
            if (!replayIsInsideTheEvents) {
                throw new IllegalArgumentException("the replay must lie inside the " + events.size()
                        + " events of the stop, was " + replayStart + " to " + replayEnd);
            }
            events = List.copyOf(events);
            silentEvents = List.copyOf(silentEvents);
            replacedSegments = List.copyOf(replacedSegments);
        }

        public Optional<Stop> originalStopOf(MatchEvent event) {
            return replacedSegments.stream()
                    .filter(Stop.class::isInstance)
                    .map(Stop.class::cast)
                    .filter(originalStop -> originalStop.events().contains(event))
                    .findFirst();
        }

        public List<MatchEvent> eventsBeforeReplay() {
            return events.subList(0, replayStart);
        }

        public List<MatchEvent> replayEvents() {
            return events.subList(replayStart, replayEnd + 1);
        }

        public List<MatchEvent> eventsAfterReplay() {
            return events.subList(replayEnd + 1, events.size());
        }

        public boolean isSilent(MatchEvent event) {
            return silentEvents.contains(event);
        }
    }
}
