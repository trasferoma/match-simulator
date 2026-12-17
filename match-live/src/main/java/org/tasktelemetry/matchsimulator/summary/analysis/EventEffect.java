package org.tasktelemetry.matchsimulator.summary.analysis;

import java.util.EnumSet;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.team.PlayStyle;

public record EventEffect(CauseKind kind, MatchSide affectedSide, int minute, double gapPer10Before,
        double gapPer10After, int minutesMeasuredBefore, int minutesMeasuredAfter,
        Optional<PlayStyle> previousStyle, Optional<PlayStyle> newStyle) {

    private static final Set<CauseKind> MEASURABLE_KINDS = EnumSet.of(CauseKind.DISMISSAL, CauseKind.INJURY,
            CauseKind.STYLE_CHANGE);

    public EventEffect {
        Objects.requireNonNull(kind, "kind must not be null");
        Objects.requireNonNull(affectedSide, "affected side must not be null");
        requireMeasurableKind(kind);
        requireNotNegative("minute", minute);
        requireNotNegative("minutes measured before", minutesMeasuredBefore);
        requireNotNegative("minutes measured after", minutesMeasuredAfter);
        Objects.requireNonNull(previousStyle, "previous style must not be null");
        Objects.requireNonNull(newStyle, "new style must not be null");
        requireStylesOnlyForStyleChange(kind, previousStyle, newStyle);
    }

    private static void requireStylesOnlyForStyleChange(CauseKind kind, Optional<PlayStyle> previousStyle,
            Optional<PlayStyle> newStyle) {
        boolean isStyleChange = kind == CauseKind.STYLE_CHANGE;
        boolean hasBothStyles = previousStyle.isPresent() && newStyle.isPresent();
        boolean hasNoStyle = previousStyle.isEmpty() && newStyle.isEmpty();
        boolean isConsistent = isStyleChange ? hasBothStyles : hasNoStyle;
        if (!isConsistent) {
            throw new IllegalArgumentException("previous and new style must be present if and only if kind is "
                    + CauseKind.STYLE_CHANGE + ", kind was " + kind);
        }
    }

    private static void requireMeasurableKind(CauseKind kind) {
        if (!MEASURABLE_KINDS.contains(kind)) {
            throw new IllegalArgumentException("kind must be one of " + MEASURABLE_KINDS + ", was " + kind);
        }
    }

    private static void requireNotNegative(String name, int value) {
        if (value < 0) {
            throw new IllegalArgumentException(name + " must not be negative, was " + value);
        }
    }
}
