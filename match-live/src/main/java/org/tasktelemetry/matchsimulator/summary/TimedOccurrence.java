package org.tasktelemetry.matchsimulator.summary;

import java.util.Objects;

import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.event.InjurySeverity;
import org.tasktelemetry.matchsimulator.engine.event.MatchTime;
import org.tasktelemetry.matchsimulator.engine.team.Player;

public sealed interface TimedOccurrence {

    MatchSide side();

    MatchTime time();

    Player player();

    record YellowCard(MatchSide side, MatchTime time, Player player) implements TimedOccurrence {

        public YellowCard {
            Objects.requireNonNull(side, "side must not be null");
            Objects.requireNonNull(time, "time must not be null");
            Objects.requireNonNull(player, "player must not be null");
        }
    }

    record Dismissal(MatchSide side, MatchTime time, Player player, boolean secondYellow)
            implements TimedOccurrence {

        public Dismissal {
            Objects.requireNonNull(side, "side must not be null");
            Objects.requireNonNull(time, "time must not be null");
            Objects.requireNonNull(player, "player must not be null");
        }
    }

    record Injury(MatchSide side, MatchTime time, Player player, InjurySeverity severity)
            implements TimedOccurrence {

        public Injury {
            Objects.requireNonNull(side, "side must not be null");
            Objects.requireNonNull(time, "time must not be null");
            Objects.requireNonNull(player, "player must not be null");
            Objects.requireNonNull(severity, "injury severity must not be null");
        }
    }

    record Substitution(MatchSide side, MatchTime time, Player leaving, Player entering)
            implements TimedOccurrence {

        public Substitution {
            Objects.requireNonNull(side, "side must not be null");
            Objects.requireNonNull(time, "time must not be null");
            Objects.requireNonNull(leaving, "leaving player must not be null");
            Objects.requireNonNull(entering, "entering player must not be null");
        }

        @Override
        public Player player() {
            return leaving;
        }
    }
}
