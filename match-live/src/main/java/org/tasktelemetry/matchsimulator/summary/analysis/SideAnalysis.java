package org.tasktelemetry.matchsimulator.summary.analysis;

import java.util.List;
import java.util.Objects;

public record SideAnalysis(MatchVerdict verdict, List<MatchCause> causes) {

    public SideAnalysis {
        Objects.requireNonNull(verdict, "verdict must not be null");
        Objects.requireNonNull(causes, "causes must not be null");
        causes = List.copyOf(causes);
    }
}
