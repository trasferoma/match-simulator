package org.tasktelemetry.matchsimulator.league.model;

import java.util.List;
import java.util.Objects;

public record SeasonCalendar(List<List<Fixture>> rounds) {

    public SeasonCalendar {
        Objects.requireNonNull(rounds, "calendar rounds must not be null");
        rounds = rounds.stream()
                .map(SeasonCalendar::copyOfRound)
                .toList();
    }

    public int roundCount() {
        return rounds.size();
    }

    public List<Fixture> fixturesOf(int round) {
        requireExistingRound(round);
        return rounds.get(round - 1);
    }

    private void requireExistingRound(int round) {
        if (round < 1 || round > rounds.size()) {
            throw new IllegalArgumentException(
                    "round must be between 1 and " + rounds.size() + ", was " + round);
        }
    }

    private static List<Fixture> copyOfRound(List<Fixture> round) {
        Objects.requireNonNull(round, "calendar round must not be null");
        return List.copyOf(round);
    }
}
