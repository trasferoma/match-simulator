package org.tasktelemetry.matchsimulator.league.presentation;

import java.util.List;
import java.util.Objects;

public record InstantResultView(
        String title,
        String homeName,
        String awayName,
        String scoreText,
        String fieldScoreLine,
        String shootoutLine,
        String qualificationLine,
        String goalsTitle,
        List<String> goals,
        String incidentsTitle,
        List<String> incidents) {

    public InstantResultView {
        Objects.requireNonNull(title, "instant result title must not be null");
        Objects.requireNonNull(homeName, "instant result home name must not be null");
        Objects.requireNonNull(awayName, "instant result away name must not be null");
        Objects.requireNonNull(scoreText, "instant result score text must not be null");
        Objects.requireNonNull(fieldScoreLine, "instant result field score line must not be null");
        Objects.requireNonNull(shootoutLine, "instant result shootout line must not be null");
        Objects.requireNonNull(qualificationLine, "instant result qualification line must not be null");
        Objects.requireNonNull(goalsTitle, "instant result goals title must not be null");
        Objects.requireNonNull(goals, "instant result goals must not be null");
        Objects.requireNonNull(incidentsTitle, "instant result incidents title must not be null");
        Objects.requireNonNull(incidents, "instant result incidents must not be null");
        goals = List.copyOf(goals);
        incidents = List.copyOf(incidents);
    }
}
