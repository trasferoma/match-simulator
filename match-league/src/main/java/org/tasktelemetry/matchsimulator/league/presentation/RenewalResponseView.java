package org.tasktelemetry.matchsimulator.league.presentation;

import java.util.Objects;

public record RenewalResponseView(String text, PlayerDetailView player) {

    public RenewalResponseView {
        Objects.requireNonNull(text, "renewal response text must not be null");
        Objects.requireNonNull(player, "renewal response player must not be null");
    }
}
