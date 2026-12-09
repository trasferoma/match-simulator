package org.tasktelemetry.matchsimulator.calibration.league;

import java.util.Locale;
import java.util.Objects;

public record CriterionOutcome(String description, double measured, double limit) {

    private static final String LINE = "criterio di arresto: %s: misurato %.3f, limite %.3f -> %s%n";
    private static final String HOLDS = "regge";
    private static final String DOES_NOT_HOLD = "NON REGGE";

    public CriterionOutcome {
        Objects.requireNonNull(description, "description must not be null");
    }

    public boolean holds() {
        return measured <= limit;
    }

    public String render() {
        String verdict = holds() ? HOLDS : DOES_NOT_HOLD;
        return String.format(Locale.ROOT, LINE, description, measured, limit, verdict);
    }
}
