package org.tasktelemetry.matchsimulator.league.presentation;

import java.util.Objects;

public record TeamChoiceLineView(String teamName, String tierLabel, String ambitionLabel) {

    public TeamChoiceLineView {
        Objects.requireNonNull(teamName, "team choice line team name must not be null");
        Objects.requireNonNull(tierLabel, "team choice line tier label must not be null");
        Objects.requireNonNull(ambitionLabel, "team choice line ambition label must not be null");
    }
}
