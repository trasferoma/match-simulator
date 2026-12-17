package org.tasktelemetry.matchsimulator.summary.analysis;

import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.team.PlayStyle;
import org.tasktelemetry.matchsimulator.engine.team.Role;

public record MatchCause(
        CauseKind kind,
        MatchSide beneficiary,
        CauseSeverity severity,
        Optional<Role> sector,
        Optional<PlayStyle> style,
        Optional<PlayStyle> otherStyle,
        List<Figure> figures,
        Optional<CoachAdvice> advice,
        Optional<PlayStyle> advisedStyle,
        Optional<MatchSide> affectedSide) {

    private static final Set<CauseKind> KINDS_WITH_AFFECTED_SIDE = EnumSet.of(CauseKind.DISMISSAL,
            CauseKind.INJURY);

    public MatchCause {
        Objects.requireNonNull(kind, "kind must not be null");
        Objects.requireNonNull(beneficiary, "beneficiary must not be null");
        Objects.requireNonNull(severity, "severity must not be null");
        Objects.requireNonNull(sector, "sector must not be null");
        Objects.requireNonNull(style, "style must not be null");
        Objects.requireNonNull(otherStyle, "other style must not be null");
        Objects.requireNonNull(figures, "figures must not be null");
        Objects.requireNonNull(advice, "advice must not be null");
        Objects.requireNonNull(advisedStyle, "advised style must not be null");
        Objects.requireNonNull(affectedSide, "affected side must not be null");
        figures = List.copyOf(figures);
        requireAffectedSideOnlyForDismissalAndInjury(kind, affectedSide);
    }

    private static void requireAffectedSideOnlyForDismissalAndInjury(CauseKind kind,
            Optional<MatchSide> affectedSide) {
        boolean expectsAffectedSide = KINDS_WITH_AFFECTED_SIDE.contains(kind);
        if (expectsAffectedSide != affectedSide.isPresent()) {
            throw new IllegalArgumentException("affected side must be present exactly for "
                    + KINDS_WITH_AFFECTED_SIDE + ", cause was " + kind + " with affected side " + affectedSide);
        }
    }
}
