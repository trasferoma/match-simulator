package org.tasktelemetry.matchsimulator.league.presentation;

import java.util.Objects;

public record TeamTrackingView(boolean tracked, String buttonLabel, String note, boolean enabled) {

    public TeamTrackingView {
        Objects.requireNonNull(buttonLabel, "tracking button label must not be null");
        Objects.requireNonNull(note, "tracking note must not be null");
    }
}
