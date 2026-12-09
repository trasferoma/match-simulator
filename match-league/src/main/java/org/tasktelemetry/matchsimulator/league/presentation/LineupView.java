package org.tasktelemetry.matchsimulator.league.presentation;

import java.util.List;
import java.util.Objects;

public record LineupView(
        List<FormationOptionView> formations,
        List<LineupButtonView> buttons,
        List<SquadGroupView> groups,
        int maxStars,
        boolean confirmEnabled,
        String notice) {

    public LineupView {
        Objects.requireNonNull(formations, "lineup view formations must not be null");
        Objects.requireNonNull(buttons, "lineup view buttons must not be null");
        Objects.requireNonNull(groups, "lineup view groups must not be null");
        Objects.requireNonNull(notice, "lineup view notice must not be null");
        formations = List.copyOf(formations);
        buttons = List.copyOf(buttons);
        groups = List.copyOf(groups);
    }
}
