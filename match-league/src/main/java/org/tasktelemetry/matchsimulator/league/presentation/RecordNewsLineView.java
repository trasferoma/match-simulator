package org.tasktelemetry.matchsimulator.league.presentation;

import java.util.Objects;

public record RecordNewsLineView(String name, String value, String holder, String previous) {

    public RecordNewsLineView {
        Objects.requireNonNull(name, "record name must not be null");
        Objects.requireNonNull(value, "record value must not be null");
        Objects.requireNonNull(holder, "record holder must not be null");
        Objects.requireNonNull(previous, "previous record must not be null");
    }
}
