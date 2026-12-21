package org.tasktelemetry.matchsimulator.calibration.moment;

import java.util.Objects;

import org.tasktelemetry.matchsimulator.engine.MatchSide;

record MomentSample(String reason, PlayedMatchEvents match, MatchSide viewpoint) {

    MomentSample {
        Objects.requireNonNull(reason, "reason must not be null");
        Objects.requireNonNull(match, "match must not be null");
        Objects.requireNonNull(viewpoint, "viewpoint must not be null");
    }
}
