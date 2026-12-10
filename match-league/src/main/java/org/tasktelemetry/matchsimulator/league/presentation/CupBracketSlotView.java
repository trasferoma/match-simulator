package org.tasktelemetry.matchsimulator.league.presentation;

import java.util.Objects;

public sealed interface CupBracketSlotView {

    record Played(CupTieView tie) implements CupBracketSlotView {

        public Played {
            Objects.requireNonNull(tie, "played bracket slot tie must not be null");
        }
    }

    record Empty() implements CupBracketSlotView {
    }
}
