package org.tasktelemetry.matchsimulator.league.presentation;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

public record RecordBoardView(String title, String notice, RecordBookResetView resetOffer,
        List<RecordBoardGroupView> groups) {

    public RecordBoardView {
        Objects.requireNonNull(title, "record board title must not be null");
        Objects.requireNonNull(notice, "record board notice must not be null");
        Objects.requireNonNull(groups, "record board groups must not be null");
        groups = List.copyOf(groups);
    }

    public Optional<RecordBookResetView> reset() {
        return Optional.ofNullable(resetOffer);
    }
}
