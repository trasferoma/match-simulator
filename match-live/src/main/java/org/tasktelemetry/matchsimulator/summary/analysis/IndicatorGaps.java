package org.tasktelemetry.matchsimulator.summary.analysis;

import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.engine.MatchSide;

public record IndicatorGaps(MatchSide viewpoint, Map<IndicatorGap, Double> gaps, List<EventEffect> effects) {

    private static final double NEUTRAL_GAP = 0.0;

    public IndicatorGaps {
        Objects.requireNonNull(viewpoint, "viewpoint must not be null");
        Objects.requireNonNull(gaps, "gaps must not be null");
        Objects.requireNonNull(effects, "effects must not be null");
        Map<IndicatorGap, Double> gapsCopy = new EnumMap<>(IndicatorGap.class);
        gapsCopy.putAll(gaps);
        if (gapsCopy.containsValue(null)) {
            throw new NullPointerException("gaps must not contain null values");
        }
        gaps = Collections.unmodifiableMap(gapsCopy);
        effects = List.copyOf(effects);
    }

    public double gap(IndicatorGap indicator) {
        return gaps.getOrDefault(indicator, NEUTRAL_GAP);
    }
}
