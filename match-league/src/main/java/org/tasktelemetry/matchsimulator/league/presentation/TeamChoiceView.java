package org.tasktelemetry.matchsimulator.league.presentation;

import java.util.List;
import java.util.Objects;

public record TeamChoiceView(List<TeamChoiceGroupView> groups) {

    public TeamChoiceView {
        Objects.requireNonNull(groups, "team choice groups must not be null");
        groups = List.copyOf(groups);
    }
}
