package org.tasktelemetry.matchsimulator.league.presentation;

import java.util.Objects;

public record RecordLineView(String name, String value, String holder, String current) {

    public RecordLineView {
        Objects.requireNonNull(name, "record name must not be null");
        Objects.requireNonNull(value, "record value must not be null");
        Objects.requireNonNull(holder, "record holder must not be null");
        Objects.requireNonNull(current, "current career total must not be null");
    }
}
