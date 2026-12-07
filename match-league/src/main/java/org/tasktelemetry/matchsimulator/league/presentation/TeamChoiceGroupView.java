package org.tasktelemetry.matchsimulator.league.presentation;

import java.util.List;
import java.util.Objects;

public record TeamChoiceGroupView(String title, List<TeamChoiceLineView> teams) {

    public TeamChoiceGroupView {
        Objects.requireNonNull(title, "team choice group title must not be null");
        Objects.requireNonNull(teams, "team choice group teams must not be null");
        teams = List.copyOf(teams);
    }
}
