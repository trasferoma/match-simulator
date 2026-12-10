package org.tasktelemetry.matchsimulator.league.presentation;

import java.util.List;
import java.util.Objects;

public record CupTurnView(
        String name,
        List<CupTieView> ties,
        String byesLabel,
        List<String> byeTeams,
        boolean userResting) {

    public CupTurnView {
        Objects.requireNonNull(name, "cup turn view name must not be null");
        Objects.requireNonNull(ties, "cup turn view ties must not be null");
        Objects.requireNonNull(byesLabel, "cup turn view byes label must not be null");
        Objects.requireNonNull(byeTeams, "cup turn view bye teams must not be null");
        ties = List.copyOf(ties);
        byeTeams = List.copyOf(byeTeams);
    }
}
