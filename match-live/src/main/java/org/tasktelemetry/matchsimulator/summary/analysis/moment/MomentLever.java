package org.tasktelemetry.matchsimulator.summary.analysis.moment;

import java.util.Objects;
import java.util.Optional;

import org.tasktelemetry.matchsimulator.engine.team.PlayStyle;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.summary.analysis.CoachAdvice;

public record MomentLever(CoachAdvice advice, Optional<Role> sector, Optional<PlayStyle> style) {

    public MomentLever {
        Objects.requireNonNull(advice, "lever advice must not be null");
        Objects.requireNonNull(sector, "lever sector must not be null");
        Objects.requireNonNull(style, "lever style must not be null");
    }
}
