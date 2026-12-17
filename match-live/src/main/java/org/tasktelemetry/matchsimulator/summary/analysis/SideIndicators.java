package org.tasktelemetry.matchsimulator.summary.analysis;

import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import org.tasktelemetry.matchsimulator.engine.team.PlayStyle;
import org.tasktelemetry.matchsimulator.engine.team.Role;

public record SideIndicators(
        Map<Role, Double> averageMen,
        Map<Role, Double> averageQuality,
        Map<Role, Double> duelsWonShare,
        Map<Role, Double> possessionShare,
        double overallPossessionShare,
        double expectedGoals,
        int goals,
        Map<ChanceOrigin, Double> expectedGoalsByOrigin,
        Map<ChanceOrigin, Integer> goalsByOrigin,
        PlayStyle dominantStyle,
        List<EventEffect> effects) {

    private static final Set<Role> SECTORS = sectors();

    public SideIndicators {
        averageMen = valuesForEverySector("average men", averageMen);
        averageQuality = valuesForEverySector("average quality", averageQuality);
        duelsWonShare = valuesForEverySector("duels won share", duelsWonShare);
        possessionShare = valuesForEverySector("possession share", possessionShare);
        expectedGoalsByOrigin = CompleteEnumMaps.everyKey("expected goals by origin", ChanceOrigin.class,
                expectedGoalsByOrigin);
        goalsByOrigin = CompleteEnumMaps.everyKey("goals by origin", ChanceOrigin.class, goalsByOrigin);
        Objects.requireNonNull(dominantStyle, "dominant style must not be null");
        Objects.requireNonNull(effects, "effects must not be null");
        effects = List.copyOf(effects);
        requireShare("overall possession share", overallPossessionShare);
        requireNotNegativeAndFinite("expected goals", expectedGoals);
        requireNotNegative("goals", goals);
    }

    private static Set<Role> sectors() {
        Set<Role> sectors = EnumSet.of(Role.DEFENDER, Role.MIDFIELDER, Role.FORWARD);
        return Collections.unmodifiableSet(sectors);
    }

    private static Map<Role, Double> valuesForEverySector(String name, Map<Role, Double> values) {
        return CompleteEnumMaps.exactKeys(name, Role.class, SECTORS, values);
    }

    private static void requireShare(String name, double value) {
        boolean isShare = value >= 0.0 && value <= 1.0;
        if (!isShare) {
            throw new IllegalArgumentException(name + " must be between 0 and 1, was " + value);
        }
    }

    private static void requireNotNegativeAndFinite(String name, double value) {
        boolean isNotNegativeAndFinite = value >= 0.0 && !Double.isInfinite(value);
        if (!isNotNegativeAndFinite) {
            throw new IllegalArgumentException(name + " must not be negative and must be finite, was " + value);
        }
    }

    private static void requireNotNegative(String name, int value) {
        if (value < 0) {
            throw new IllegalArgumentException(name + " must not be negative, was " + value);
        }
    }
}
