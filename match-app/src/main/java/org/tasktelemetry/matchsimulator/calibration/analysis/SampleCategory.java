package org.tasktelemetry.matchsimulator.calibration.analysis;

import java.util.Objects;
import java.util.function.Predicate;
import java.util.function.ToIntFunction;

record SampleCategory(String reason, Predicate<SampleCandidate> accepts, ToIntFunction<SampleCandidate> rank) {

    SampleCategory {
        Objects.requireNonNull(reason, "reason must not be null");
        Objects.requireNonNull(accepts, "accepts must not be null");
        Objects.requireNonNull(rank, "rank must not be null");
    }
}
