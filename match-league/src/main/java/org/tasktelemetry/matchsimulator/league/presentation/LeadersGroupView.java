package org.tasktelemetry.matchsimulator.league.presentation;

import java.util.List;
import java.util.Objects;

public record LeadersGroupView(String title, String scorersTitle, List<LeaderLineView> scorerLines,
        String scorersEmptyText, String goalkeepersTitle, List<LeaderLineView> goalkeeperLines,
        String goalkeepersEmptyText) {

    public LeadersGroupView {
        Objects.requireNonNull(title, "leaders group title must not be null");
        Objects.requireNonNull(scorersTitle, "leaders group scorers title must not be null");
        Objects.requireNonNull(scorerLines, "leaders group scorer lines must not be null");
        Objects.requireNonNull(scorersEmptyText, "leaders group scorers empty text must not be null");
        Objects.requireNonNull(goalkeepersTitle, "leaders group goalkeepers title must not be null");
        Objects.requireNonNull(goalkeeperLines, "leaders group goalkeeper lines must not be null");
        Objects.requireNonNull(goalkeepersEmptyText, "leaders group goalkeepers empty text must not be null");
        scorerLines = List.copyOf(scorerLines);
        goalkeeperLines = List.copyOf(goalkeeperLines);
    }
}
