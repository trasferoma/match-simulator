package org.tasktelemetry.matchsimulator.summary.analysis.moment;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class MomentReadingConfigTest {

    private static final MomentReadingConfig DEFAULTS = MomentReadingConfig.defaults();

    @ParameterizedTest(name = "{0}")
    @MethodSource("invalidConfigurations")
    void rejectsAConfigurationThatBreaksARule(String description, Supplier<MomentReadingConfig> configuration) {
        assertThrows(IllegalArgumentException.class, configuration::get, description);
    }

    @Test
    void acceptsTheDefaultsWithEveryKindAndBothScopesCovered() {
        MomentReadingConfig defaults = assertDoesNotThrow(MomentReadingConfig::defaults);

        assertEquals(MomentKind.values().length, defaults.thresholds().size());
        assertEquals(MomentKind.values().length, defaults.quietMinutes().size());
        assertEquals(MomentKind.values().length, defaults.priority().size());
    }

    static Stream<Arguments> invalidConfigurations() {
        return Stream.of(
                invalid("notice equal to zero", () -> withThresholds(new MomentThresholds(0.0, 1.0))),
                invalid("negative notice", () -> withThresholds(new MomentThresholds(-1.0, 1.0))),
                invalid("notice equal to critical", () -> withThresholds(new MomentThresholds(1.0, 1.0))),
                invalid("notice above critical", () -> withThresholds(new MomentThresholds(2.0, 1.0))),
                invalid("critical not finite",
                        () -> withThresholds(new MomentThresholds(1.0, Double.POSITIVE_INFINITY))),
                invalid("thresholds missing a kind", MomentReadingConfigTest::withoutOneThreshold),
                invalid("quiet minutes missing a kind", MomentReadingConfigTest::withoutOneQuietMinutes),
                invalid("quiet minutes below one", MomentReadingConfigTest::withZeroQuietMinutes),
                invalid("recent window below one", () -> withLimits(0, 15, 5, 3)),
                invalid("minimum played minutes below one", () -> withLimits(15, 0, 5, 3)),
                invalid("check cadence below one", () -> withLimits(15, 15, 0, 3)),
                invalid("no finding allowed", () -> withLimits(15, 15, 5, 0)),
                invalid("priority missing a kind", () -> withPriority(priorityWithoutALastKind())),
                invalid("priority repeating a kind", () -> withPriority(priorityRepeatingAKind())));
    }

    private static Arguments invalid(String description, Supplier<MomentReadingConfig> configuration) {
        return Arguments.of(description, configuration);
    }

    private static MomentReadingConfig withThresholds(MomentThresholds replacement) {
        Map<MomentKind, KindThresholds> thresholds = new EnumMap<>(DEFAULTS.thresholds());
        thresholds.put(MomentKind.MIDFIELD, new KindThresholds(replacement, replacement));
        return configuration(thresholds, DEFAULTS.quietMinutes(), DEFAULTS.priority());
    }

    private static MomentReadingConfig withoutOneThreshold() {
        Map<MomentKind, KindThresholds> thresholds = new EnumMap<>(DEFAULTS.thresholds());
        thresholds.remove(MomentKind.CHANCES);
        return configuration(thresholds, DEFAULTS.quietMinutes(), DEFAULTS.priority());
    }

    private static MomentReadingConfig withoutOneQuietMinutes() {
        Map<MomentKind, Integer> quietMinutes = new EnumMap<>(DEFAULTS.quietMinutes());
        quietMinutes.remove(MomentKind.CHANCES);
        return configuration(DEFAULTS.thresholds(), quietMinutes, DEFAULTS.priority());
    }

    private static MomentReadingConfig withZeroQuietMinutes() {
        Map<MomentKind, Integer> quietMinutes = new EnumMap<>(DEFAULTS.quietMinutes());
        quietMinutes.put(MomentKind.ATTACK, 0);
        return configuration(DEFAULTS.thresholds(), quietMinutes, DEFAULTS.priority());
    }

    private static MomentReadingConfig withPriority(List<MomentKind> priority) {
        return configuration(DEFAULTS.thresholds(), DEFAULTS.quietMinutes(), priority);
    }

    private static MomentReadingConfig withLimits(int windowMinutes, int minimumMinutes, int checkEveryMinutes,
            int maxFindings) {
        return new MomentReadingConfig(windowMinutes, minimumMinutes, checkEveryMinutes, maxFindings,
                DEFAULTS.thresholds(), DEFAULTS.quietMinutes(), DEFAULTS.levers(), DEFAULTS.priority());
    }

    private static MomentReadingConfig configuration(Map<MomentKind, KindThresholds> thresholds,
            Map<MomentKind, Integer> quietMinutes, List<MomentKind> priority) {
        return new MomentReadingConfig(DEFAULTS.recentWindowMinutes(), DEFAULTS.minimumPlayedMinutes(),
                DEFAULTS.checkEveryMinutes(), DEFAULTS.maxFindings(), thresholds, quietMinutes, DEFAULTS.levers(),
                priority);
    }

    private static List<MomentKind> priorityWithoutALastKind() {
        List<MomentKind> priority = new ArrayList<>(DEFAULTS.priority());
        priority.remove(priority.size() - 1);
        return priority;
    }

    private static List<MomentKind> priorityRepeatingAKind() {
        List<MomentKind> priority = new ArrayList<>(DEFAULTS.priority());
        priority.set(priority.size() - 1, priority.get(0));
        return priority;
    }
}
