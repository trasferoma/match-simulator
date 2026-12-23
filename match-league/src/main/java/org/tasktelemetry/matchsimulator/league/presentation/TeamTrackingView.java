package org.tasktelemetry.matchsimulator.league.presentation;

import java.util.Objects;

public record TeamTrackingView(boolean tracked, String buttonLabel, boolean enabled) {

    public TeamTrackingView {
        Objects.requireNonNull(buttonLabel, "tracking button label must not be null");
    }
}
