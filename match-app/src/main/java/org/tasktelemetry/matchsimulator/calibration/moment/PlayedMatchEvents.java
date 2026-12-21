package org.tasktelemetry.matchsimulator.calibration.moment;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.engine.event.MatchEvent;
import org.tasktelemetry.matchsimulator.engine.team.Team;
import org.tasktelemetry.matchsimulator.narration.TeamNames;

record PlayedMatchEvents(Team home, Team away, TeamNames names, long seed, List<List<MatchEvent>> batches) {

    private static final int SECONDS_PER_MINUTE = 60;

    PlayedMatchEvents {
        Objects.requireNonNull(home, "home team must not be null");
        Objects.requireNonNull(away, "away team must not be null");
        Objects.requireNonNull(names, "team names must not be null");
        Objects.requireNonNull(batches, "batches must not be null");
        batches = List.copyOf(batches);
    }

    List<MatchEvent> events() {
        return batches.stream()
                .flatMap(List::stream)
                .toList();
    }

    List<List<MatchEvent>> eventsAtChecks(int firstCheckMinute, int checkEveryMinutes) {
        List<List<MatchEvent>> checks = new ArrayList<>();
        List<MatchEvent> received = new ArrayList<>();
        int playedSeconds = 0;
        int nextCheckMinute = firstCheckMinute;
        for (List<MatchEvent> batch : batches) {
            received.addAll(batch);
            playedSeconds += playedSecondsOf(batch);
            int playedMinute = playedSeconds / SECONDS_PER_MINUTE;
            if (playedMinute >= nextCheckMinute) {
                List<MatchEvent> checked = List.copyOf(received);
                checks.add(checked);
                nextCheckMinute = playedMinute + checkEveryMinutes;
            }
        }
        return checks;
    }

    List<MatchEvent> eventsPlayedUntilMinute(int minute) {
        List<MatchEvent> received = new ArrayList<>();
        int playedSeconds = 0;
        for (List<MatchEvent> batch : batches) {
            received.addAll(batch);
            playedSeconds += playedSecondsOf(batch);
            if (playedSeconds / SECONDS_PER_MINUTE >= minute) {
                break;
            }
        }
        return List.copyOf(received);
    }

    private static int playedSecondsOf(List<MatchEvent> batch) {
        return batch.stream()
                .filter(event -> !event.type().isShootout())
                .mapToInt(MatchEvent::durationSeconds)
                .sum();
    }
}
