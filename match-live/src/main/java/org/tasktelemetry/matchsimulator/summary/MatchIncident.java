package org.tasktelemetry.matchsimulator.summary;

import java.util.Objects;

import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.event.InjurySeverity;
import org.tasktelemetry.matchsimulator.engine.team.Player;

public sealed interface MatchIncident {

    MatchSide side();

    Player player();

    record SentOff(MatchSide side, Player player) implements MatchIncident {

        public SentOff {
            Objects.requireNonNull(side, "side must not be null");
            Objects.requireNonNull(player, "player must not be null");
        }
    }

    record Injured(MatchSide side, Player player, InjurySeverity severity) implements MatchIncident {

        public Injured {
            Objects.requireNonNull(side, "side must not be null");
            Objects.requireNonNull(player, "player must not be null");
            Objects.requireNonNull(severity, "injury severity must not be null");
        }
    }
}
