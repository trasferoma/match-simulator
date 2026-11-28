package org.tasktelemetry.matchsimulator.dugout;

import java.util.List;

public record DugoutView(List<String> header, List<RosterSection> sections, List<String> plannedMoves,
        List<FormationChoice> formationChoices, List<StyleChoice> styleChoices) {

    public DugoutView {
        header = List.copyOf(header);
        sections = List.copyOf(sections);
        plannedMoves = List.copyOf(plannedMoves);
        formationChoices = List.copyOf(formationChoices);
        styleChoices = List.copyOf(styleChoices);
    }
}
