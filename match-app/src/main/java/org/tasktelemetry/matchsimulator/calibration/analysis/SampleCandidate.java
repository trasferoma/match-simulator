package org.tasktelemetry.matchsimulator.calibration.analysis;

import java.util.List;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.summary.analysis.CauseKind;
import org.tasktelemetry.matchsimulator.summary.analysis.MatchCause;
import org.tasktelemetry.matchsimulator.summary.analysis.MatchVerdict;
import org.tasktelemetry.matchsimulator.summary.analysis.SideAnalysis;

record SampleCandidate(AnalysedMatch match, MatchSide viewpoint) {

    private static final int ABSENT = -1;

    SampleCandidate {
        Objects.requireNonNull(match, "match must not be null");
        Objects.requireNonNull(viewpoint, "viewpoint must not be null");
    }

    MatchVerdict verdict() {
        return sideAnalysis().verdict();
    }

    List<MatchCause> causes() {
        return sideAnalysis().causes();
    }

    boolean hasCause(CauseKind kind) {
        return strongestSeverityOf(kind) != ABSENT;
    }

    int strongestSeverityOf(CauseKind kind) {
        return causes().stream()
                .filter(cause -> cause.kind() == kind)
                .mapToInt(cause -> cause.severity().ordinal())
                .max()
                .orElse(ABSENT);
    }

    private SideAnalysis sideAnalysis() {
        return match.analysis().of(viewpoint);
    }
}
