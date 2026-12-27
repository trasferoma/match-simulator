package org.tasktelemetry.matchsimulator.league.presentation;

import java.util.Objects;

public record RecordBookResetView(String buttonLabel, String question, String confirmLabel, String cancelLabel) {

    public RecordBookResetView {
        Objects.requireNonNull(buttonLabel, "reset button label must not be null");
        Objects.requireNonNull(question, "reset question must not be null");
        Objects.requireNonNull(confirmLabel, "reset confirm label must not be null");
        Objects.requireNonNull(cancelLabel, "reset cancel label must not be null");
    }
}
