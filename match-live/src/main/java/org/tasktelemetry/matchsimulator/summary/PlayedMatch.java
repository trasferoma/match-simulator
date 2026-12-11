package org.tasktelemetry.matchsimulator.summary;

import java.util.List;

import org.tasktelemetry.matchsimulator.engine.event.MatchEvent;

record PlayedMatch(List<MatchEvent> events, int finalMinute) {

    private static final int NO_EVENTS_MINUTE = 0;

    static PlayedMatch of(List<MatchEvent> allEvents) {
        List<MatchEvent> playedEvents = excludeShootout(allEvents);
        int finalMinute = findFinalMinute(playedEvents);
        return new PlayedMatch(playedEvents, finalMinute);
    }

    private static List<MatchEvent> excludeShootout(List<MatchEvent> allEvents) {
        return allEvents.stream()
                .filter(event -> !event.type().isShootout())
                .toList();
    }

    private static int findFinalMinute(List<MatchEvent> playedEvents) {
        if (playedEvents.isEmpty()) {
            return NO_EVENTS_MINUTE;
        }
        int lastIndex = playedEvents.size() - 1;
        MatchEvent lastEvent = playedEvents.get(lastIndex);
        return lastEvent.time().minute();
    }
}
