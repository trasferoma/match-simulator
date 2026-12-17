package org.tasktelemetry.matchsimulator.summary.analysis;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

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
import org.tasktelemetry.matchsimulator.engine.team.PlayStyle;
import org.tasktelemetry.matchsimulator.engine.team.Role;

class AnalysisConfigTest {

    private static final AnalysisConfig DEFAULTS = AnalysisConfig.defaults();

    @ParameterizedTest(name = "{0}")
    @MethodSource("invalidConfigurations")
    void rejectsAConfigurationThatBreaksARule(String description, Supplier<AnalysisConfig> configuration) {
        assertThrows(IllegalArgumentException.class, configuration::get, description);
    }

    @Test
    void acceptsTheDefaults() {
        AnalysisConfig defaults = assertDoesNotThrow(AnalysisConfig::defaults);

        assertEquals(IndicatorGap.values().length, defaults.thresholds().size());
        assertTrue(defaults.styleAdvantageNoiseMargin() > 0.0);
    }

    @Test
    void acceptsAnAntisymmetricTableWithNonZeroValues() {
        Map<PlayStyle, Map<PlayStyle, Double>> table = neutralTable();
        table.get(PlayStyle.ATTACKING).put(PlayStyle.DEFENSIVE, 0.3);
        table.get(PlayStyle.DEFENSIVE).put(PlayStyle.ATTACKING, -0.3);

        StyleAdvantages advantages = new StyleAdvantages(table);

        assertEquals(0.3, advantages.of(PlayStyle.ATTACKING, PlayStyle.DEFENSIVE), 1e-12);
        assertEquals(-0.3, advantages.of(PlayStyle.DEFENSIVE, PlayStyle.ATTACKING), 1e-12);
    }

    static Stream<Arguments> invalidConfigurations() {
        return Stream.of(
                invalid("threshold equal to zero", () -> withThresholds(new SeverityThresholds(0.0, 1.0, 2.0))),
                invalid("negative threshold", () -> withThresholds(new SeverityThresholds(-1.0, 1.0, 2.0))),
                invalid("moderate equal to strong", () -> withThresholds(new SeverityThresholds(1.0, 1.0, 2.0))),
                invalid("strong above extreme", () -> withThresholds(new SeverityThresholds(1.0, 3.0, 2.0))),
                invalid("threshold not finite",
                        () -> withThresholds(new SeverityThresholds(1.0, 2.0, Double.POSITIVE_INFINITY))),
                invalid("thresholds missing an indicator gap", AnalysisConfigTest::withoutOneThreshold),
                invalid("style table missing a style", () -> withStyleTable(tableWithoutAStyle())),
                invalid("style table with a non-zero diagonal", () -> withStyleTable(tableWithNonZeroDiagonal())),
                invalid("style table not antisymmetric", () -> withStyleTable(tableNotAntisymmetric())),
                invalid("reference men with no men in a sector", () -> withReferenceMen(0)),
                invalid("reference men missing a sector", AnalysisConfigTest::withoutAReferenceSector),
                invalid("negative noise margin", () -> withNoiseMargin(-0.1)),
                invalid("no cause allowed", () -> withLimits(15, 5, 0)),
                invalid("no goal needed for an action cause", AnalysisConfigTest::withoutGoalsNeededForActionCause),
                invalid("minimum minutes below one", () -> withLimits(15, 0, 4)),
                invalid("window shorter than minimum", () -> withLimits(4, 5, 4)),
                invalid("priority missing a cause kind", () -> withPriority(priorityWithoutALastKind())),
                invalid("priority repeating a cause kind", () -> withPriority(priorityRepeatingAKind())));
    }

    private static Arguments invalid(String description, Supplier<AnalysisConfig> configuration) {
        return Arguments.of(description, configuration);
    }

    private static AnalysisConfig withThresholds(SeverityThresholds replacement) {
        Map<IndicatorGap, SeverityThresholds> thresholds = new EnumMap<>(DEFAULTS.thresholds());
        thresholds.put(IndicatorGap.LUCK, replacement);
        return configuration(thresholds, DEFAULTS.styleAdvantages(), DEFAULTS.styleAdvantageNoiseMargin(),
                DEFAULTS.effectWindowMinutes(), DEFAULTS.effectMinimumMinutes(), DEFAULTS.maxCauses(),
                DEFAULTS.priority());
    }

    private static AnalysisConfig withoutOneThreshold() {
        Map<IndicatorGap, SeverityThresholds> thresholds = new EnumMap<>(DEFAULTS.thresholds());
        thresholds.remove(IndicatorGap.LUCK);
        return configuration(thresholds, DEFAULTS.styleAdvantages(), DEFAULTS.styleAdvantageNoiseMargin(),
                DEFAULTS.effectWindowMinutes(), DEFAULTS.effectMinimumMinutes(), DEFAULTS.maxCauses(),
                DEFAULTS.priority());
    }

    private static AnalysisConfig withStyleTable(Map<PlayStyle, Map<PlayStyle, Double>> table) {
        StyleAdvantages advantages = new StyleAdvantages(table);
        return configuration(DEFAULTS.thresholds(), advantages, DEFAULTS.styleAdvantageNoiseMargin(),
                DEFAULTS.effectWindowMinutes(), DEFAULTS.effectMinimumMinutes(), DEFAULTS.maxCauses(),
                DEFAULTS.priority());
    }

    private static AnalysisConfig withNoiseMargin(double margin) {
        return configuration(DEFAULTS.thresholds(), DEFAULTS.styleAdvantages(), margin,
                DEFAULTS.effectWindowMinutes(), DEFAULTS.effectMinimumMinutes(), DEFAULTS.maxCauses(),
                DEFAULTS.priority());
    }

    private static AnalysisConfig withLimits(int windowMinutes, int minimumMinutes, int maxCauses) {
        return configuration(DEFAULTS.thresholds(), DEFAULTS.styleAdvantages(),
                DEFAULTS.styleAdvantageNoiseMargin(), windowMinutes, minimumMinutes, maxCauses,
                DEFAULTS.priority());
    }

    private static AnalysisConfig withoutGoalsNeededForActionCause() {
        return new AnalysisConfig(DEFAULTS.thresholds(), DEFAULTS.styleAdvantages(), DEFAULTS.referenceMen(),
                DEFAULTS.styleAdvantageNoiseMargin(), DEFAULTS.sectorConfirmationLevel(),
                DEFAULTS.effectWindowMinutes(), DEFAULTS.effectMinimumMinutes(), DEFAULTS.maxCauses(), 0,
                DEFAULTS.priority());
    }

    private static AnalysisConfig withPriority(List<CauseKind> priority) {
        return configuration(DEFAULTS.thresholds(), DEFAULTS.styleAdvantages(),
                DEFAULTS.styleAdvantageNoiseMargin(), DEFAULTS.effectWindowMinutes(),
                DEFAULTS.effectMinimumMinutes(), DEFAULTS.maxCauses(), priority);
    }

    private static AnalysisConfig configuration(Map<IndicatorGap, SeverityThresholds> thresholds,
            StyleAdvantages advantages, double noiseMargin, int windowMinutes, int minimumMinutes, int maxCauses,
            List<CauseKind> priority) {
        return new AnalysisConfig(thresholds, advantages, DEFAULTS.referenceMen(), noiseMargin,
                DEFAULTS.sectorConfirmationLevel(), windowMinutes, minimumMinutes, maxCauses,
                DEFAULTS.minimumGoalsForActionCause(), priority);
    }

    private static AnalysisConfig withReferenceMen(int forwards) {
        Map<Role, Integer> referenceMen = new EnumMap<>(DEFAULTS.referenceMen());
        referenceMen.put(Role.FORWARD, forwards);
        return new AnalysisConfig(DEFAULTS.thresholds(), DEFAULTS.styleAdvantages(), referenceMen,
                DEFAULTS.styleAdvantageNoiseMargin(), DEFAULTS.sectorConfirmationLevel(),
                DEFAULTS.effectWindowMinutes(), DEFAULTS.effectMinimumMinutes(), DEFAULTS.maxCauses(),
                DEFAULTS.minimumGoalsForActionCause(), DEFAULTS.priority());
    }

    private static AnalysisConfig withoutAReferenceSector() {
        Map<Role, Integer> referenceMen = new EnumMap<>(DEFAULTS.referenceMen());
        referenceMen.remove(Role.FORWARD);
        return new AnalysisConfig(DEFAULTS.thresholds(), DEFAULTS.styleAdvantages(), referenceMen,
                DEFAULTS.styleAdvantageNoiseMargin(), DEFAULTS.sectorConfirmationLevel(),
                DEFAULTS.effectWindowMinutes(), DEFAULTS.effectMinimumMinutes(), DEFAULTS.maxCauses(),
                DEFAULTS.minimumGoalsForActionCause(), DEFAULTS.priority());
    }

    private static Map<PlayStyle, Map<PlayStyle, Double>> neutralTable() {
        Map<PlayStyle, Map<PlayStyle, Double>> table = new EnumMap<>(PlayStyle.class);
        for (PlayStyle first : PlayStyle.values()) {
            Map<PlayStyle, Double> row = new EnumMap<>(PlayStyle.class);
            for (PlayStyle against : PlayStyle.values()) {
                row.put(against, 0.0);
            }
            table.put(first, row);
        }
        return table;
    }

    private static Map<PlayStyle, Map<PlayStyle, Double>> tableWithoutAStyle() {
        Map<PlayStyle, Map<PlayStyle, Double>> table = neutralTable();
        table.remove(PlayStyle.COUNTER_ATTACK);
        return table;
    }

    private static Map<PlayStyle, Map<PlayStyle, Double>> tableWithNonZeroDiagonal() {
        Map<PlayStyle, Map<PlayStyle, Double>> table = neutralTable();
        table.get(PlayStyle.BALANCED).put(PlayStyle.BALANCED, 0.2);
        return table;
    }

    private static Map<PlayStyle, Map<PlayStyle, Double>> tableNotAntisymmetric() {
        Map<PlayStyle, Map<PlayStyle, Double>> table = neutralTable();
        table.get(PlayStyle.ATTACKING).put(PlayStyle.DEFENSIVE, 0.3);
        table.get(PlayStyle.DEFENSIVE).put(PlayStyle.ATTACKING, 0.3);
        return table;
    }

    private static List<CauseKind> priorityWithoutALastKind() {
        List<CauseKind> priority = new ArrayList<>(DEFAULTS.priority());
        priority.remove(priority.size() - 1);
        return priority;
    }

    private static List<CauseKind> priorityRepeatingAKind() {
        List<CauseKind> priority = new ArrayList<>(DEFAULTS.priority());
        priority.set(priority.size() - 1, priority.get(0));
        return priority;
    }
}
