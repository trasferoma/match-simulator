package org.tasktelemetry.matchsimulator.summary.analysis;

import java.util.List;

import org.tasktelemetry.matchsimulator.engine.event.MatchEvent;

final class PlayedEvents {

    private PlayedEvents() {
    }

    static List<MatchEvent> of(List<MatchEvent> allEvents) {
        return allEvents.stream()
                .filter(event -> !event.type().isShootout())
                .toList();
    }
}
