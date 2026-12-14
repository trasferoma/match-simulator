package org.tasktelemetry.matchsimulator.calibration.league;

import java.util.List;
import java.util.Objects;

public record ClubTurnover(int expiredLeavers, int otherLeavers, List<Replacement> replacements) {

    public ClubTurnover {
        Objects.requireNonNull(replacements, "replacements must not be null");
        replacements = List.copyOf(replacements);
    }

    public static ClubTurnover none() {
        List<Replacement> noReplacements = List.of();
        return new ClubTurnover(0, 0, noReplacements);
    }
}
