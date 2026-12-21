package org.tasktelemetry.matchsimulator.summary.analysis.moment;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.team.PlayStyle;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.summary.analysis.CoachAdvice;
import org.tasktelemetry.matchsimulator.summary.analysis.Figure;

public record MomentFinding(MomentKind kind, MatchSide beneficiary, MomentLevel level, double value,
        List<Figure> figures, Optional<CoachAdvice> advice, Optional<Role> adviceSector,
        Optional<PlayStyle> advisedStyle) {

    public MomentFinding {
        Objects.requireNonNull(kind, "finding kind must not be null");
        Objects.requireNonNull(beneficiary, "finding beneficiary must not be null");
        Objects.requireNonNull(level, "finding level must not be null");
        Objects.requireNonNull(figures, "finding figures must not be null");
        Objects.requireNonNull(advice, "finding advice must not be null");
        Objects.requireNonNull(adviceSector, "finding advice sector must not be null");
        Objects.requireNonNull(advisedStyle, "finding advised style must not be null");
        requireNotNegativeAndFinite(value);
        figures = List.copyOf(figures);
    }

    private static void requireNotNegativeAndFinite(double value) {
        boolean isNotNegativeAndFinite = value >= 0.0 && Double.isFinite(value);
        if (!isNotNegativeAndFinite) {
            throw new IllegalArgumentException("finding value must not be negative and must be finite, was " + value);
        }
    }
}
