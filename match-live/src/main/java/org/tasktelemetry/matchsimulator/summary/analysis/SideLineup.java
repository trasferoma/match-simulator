package org.tasktelemetry.matchsimulator.summary.analysis;

import java.util.Objects;

public record SideLineup(FieldSetup start, FieldSetup end) {

    public SideLineup {
        Objects.requireNonNull(start, "start setup must not be null");
        Objects.requireNonNull(end, "end setup must not be null");
    }

    public boolean hasChanged() {
        return !start.equals(end);
    }
}
