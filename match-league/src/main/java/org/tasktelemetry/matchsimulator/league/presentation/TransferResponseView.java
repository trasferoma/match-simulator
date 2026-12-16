package org.tasktelemetry.matchsimulator.league.presentation;

import java.util.Objects;

public record TransferResponseView(String response, PlayerDetailView detail) {

    public TransferResponseView {
        Objects.requireNonNull(response, "transfer response must not be null");
        Objects.requireNonNull(detail, "transfer response detail must not be null");
    }
}
