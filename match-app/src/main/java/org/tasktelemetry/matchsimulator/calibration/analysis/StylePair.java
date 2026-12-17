package org.tasktelemetry.matchsimulator.calibration.analysis;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.engine.team.PlayStyle;

record StylePair(PlayStyle first, PlayStyle second) {

    private static final List<StylePair> ALL = listAllPairs();

    StylePair {
        Objects.requireNonNull(first, "first style must not be null");
        Objects.requireNonNull(second, "second style must not be null");
        if (first.ordinal() >= second.ordinal()) {
            throw new IllegalArgumentException("first style must precede the second in declaration order, was "
                    + first + " and " + second);
        }
    }

    static List<StylePair> all() {
        return ALL;
    }

    static StylePair of(PlayStyle one, PlayStyle other) {
        if (one.ordinal() < other.ordinal()) {
            return new StylePair(one, other);
        }
        return new StylePair(other, one);
    }

    private static List<StylePair> listAllPairs() {
        PlayStyle[] styles = PlayStyle.values();
        List<StylePair> pairs = new ArrayList<>();
        for (int first = 0; first < styles.length; first++) {
            for (int second = first + 1; second < styles.length; second++) {
                StylePair pair = new StylePair(styles[first], styles[second]);
                pairs.add(pair);
            }
        }
        return List.copyOf(pairs);
    }
}
