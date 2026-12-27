package org.tasktelemetry.matchsimulator.league.presentation;

import java.util.List;
import java.util.Objects;

public record RecordNewsView(String title, List<RecordNewsGroupView> groups) {

    public RecordNewsView {
        Objects.requireNonNull(title, "record news title must not be null");
        Objects.requireNonNull(groups, "record news groups must not be null");
        groups = List.copyOf(groups);
    }
}
