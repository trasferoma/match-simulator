package org.tasktelemetry.matchsimulator.calibration.analysis;

import java.util.Objects;

record AnalysisSample(String reason, SampleCandidate candidate) {

    AnalysisSample {
        Objects.requireNonNull(reason, "reason must not be null");
        Objects.requireNonNull(candidate, "candidate must not be null");
    }
}
