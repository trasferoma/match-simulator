package org.tasktelemetry.matchsimulator.summary.analysis;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;

import org.tasktelemetry.matchsimulator.engine.team.PlayStyle;

public record StyleAdvantages(Map<PlayStyle, Map<PlayStyle, Double>> goalDifferencePerMatch) {

    private static final double ANTISYMMETRY_TOLERANCE = 1e-9;

    public StyleAdvantages {
        Map<PlayStyle, Map<PlayStyle, Double>> rows = CompleteEnumMaps.everyKey("goal difference per match",
                PlayStyle.class, goalDifferencePerMatch);
        Map<PlayStyle, Map<PlayStyle, Double>> table = new EnumMap<>(PlayStyle.class);
        for (PlayStyle first : PlayStyle.values()) {
            Map<PlayStyle, Double> row = rows.get(first);
            String rowName = "goal difference per match for " + first;
            Map<PlayStyle, Double> rowCopy = CompleteEnumMaps.everyKey(rowName, PlayStyle.class, row);
            table.put(first, rowCopy);
        }
        requireZeroDiagonal(table);
        requireAntisymmetric(table);
        goalDifferencePerMatch = Collections.unmodifiableMap(table);
    }

    public double of(PlayStyle first, PlayStyle against) {
        Map<PlayStyle, Double> row = goalDifferencePerMatch.get(first);
        return row.get(against);
    }

    private static void requireZeroDiagonal(Map<PlayStyle, Map<PlayStyle, Double>> table) {
        for (PlayStyle style : PlayStyle.values()) {
            double againstItself = table.get(style).get(style);
            if (againstItself != 0.0) {
                throw new IllegalArgumentException("goal difference per match of " + style
                        + " against itself must be 0.0, was " + againstItself);
            }
        }
    }

    private static void requireAntisymmetric(Map<PlayStyle, Map<PlayStyle, Double>> table) {
        for (PlayStyle first : PlayStyle.values()) {
            for (PlayStyle second : PlayStyle.values()) {
                double forward = table.get(first).get(second);
                double backward = table.get(second).get(first);
                boolean isAntisymmetric = Math.abs(forward + backward) <= ANTISYMMETRY_TOLERANCE;
                if (!isAntisymmetric) {
                    throw new IllegalArgumentException("goal difference per match must be antisymmetric: "
                            + first + " against " + second + " was " + forward + " but " + second + " against "
                            + first + " was " + backward);
                }
            }
        }
    }
}
