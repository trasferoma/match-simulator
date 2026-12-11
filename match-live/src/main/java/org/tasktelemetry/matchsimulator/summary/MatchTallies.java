package org.tasktelemetry.matchsimulator.summary;

import java.util.List;
import java.util.Objects;

public record MatchTallies(List<PlayerTally> home, List<PlayerTally> away) {

    public MatchTallies {
        Objects.requireNonNull(home, "home tallies must not be null");
        Objects.requireNonNull(away, "away tallies must not be null");
        home = List.copyOf(home);
        away = List.copyOf(away);
    }

    public static MatchTallies none() {
        List<PlayerTally> noTallies = List.of();
        return new MatchTallies(noTallies, noTallies);
    }
}
