package org.tasktelemetry.matchsimulator.summary.analysis;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import org.tasktelemetry.matchsimulator.engine.team.PlayStyle;
import org.tasktelemetry.matchsimulator.engine.team.Role;

public record AnalysisConfig(
        Map<IndicatorGap, SeverityThresholds> thresholds,
        StyleAdvantages styleAdvantages,
        Map<Role, Integer> referenceMen,
        double styleAdvantageNoiseMargin,
        CauseSeverity sectorConfirmationLevel,
        int effectWindowMinutes,
        int effectMinimumMinutes,
        int maxCauses,
        int minimumGoalsForActionCause,
        List<CauseKind> priority) {

    private static final Set<Role> FIELD_SECTORS = EnumSet.of(Role.DEFENDER, Role.MIDFIELDER, Role.FORWARD);
    private static final int REFERENCE_DEFENDERS = 4;
    private static final int REFERENCE_MIDFIELDERS = 4;
    private static final int REFERENCE_FORWARDS = 2;
    private static final double STYLE_ADVANTAGE_NOISE_MARGIN = 0.047;
    private static final CauseSeverity PROVISIONAL_SECTOR_CONFIRMATION_LEVEL = CauseSeverity.MODERATE;
    private static final int PROVISIONAL_EFFECT_WINDOW_MINUTES = 15;
    private static final int EFFECT_MINIMUM_MINUTES = 10;
    private static final int PROVISIONAL_MAX_CAUSES = 4;
    private static final int MINIMUM_GOALS_FOR_ACTION_CAUSE = 1;
    private static final List<CauseKind> PROVISIONAL_PRIORITY = List.of(CauseKind.LUCK, CauseKind.DISMISSAL,
            CauseKind.INJURY, CauseKind.COUNTER_ATTACKS, CauseKind.SET_PIECES, CauseKind.HEADERS_FROM_PLAY,
            CauseKind.SECTOR_NUMBERS, CauseKind.SECTOR_QUALITY, CauseKind.OPPONENT_STYLE, CauseKind.STYLE_CHANGE);

    public AnalysisConfig {
        thresholds = CompleteEnumMaps.everyKey("thresholds", IndicatorGap.class, thresholds);
        Objects.requireNonNull(styleAdvantages, "style advantages must not be null");
        Objects.requireNonNull(sectorConfirmationLevel, "sector confirmation level must not be null");
        Objects.requireNonNull(priority, "priority must not be null");
        referenceMen = CompleteEnumMaps.exactKeys("reference men", Role.class, FIELD_SECTORS, referenceMen);
        requirePositiveMen(referenceMen);
        requireNotNegativeAndFinite("style advantage noise margin", styleAdvantageNoiseMargin);
        requireEffectWindows(effectWindowMinutes, effectMinimumMinutes);
        requireAtLeastOneCause(maxCauses);
        requireAtLeastOneGoal(minimumGoalsForActionCause);
        priority = List.copyOf(priority);
        requireEveryCauseKindOnce(priority);
    }

    public static AnalysisConfig defaults() {
        Map<IndicatorGap, SeverityThresholds> thresholds = measuredThresholds();
        StyleAdvantages styleAdvantages = measuredStyleAdvantages();
        Map<Role, Integer> referenceMen = referenceFormationMen();
        return new AnalysisConfig(thresholds, styleAdvantages, referenceMen, STYLE_ADVANTAGE_NOISE_MARGIN,
                PROVISIONAL_SECTOR_CONFIRMATION_LEVEL, PROVISIONAL_EFFECT_WINDOW_MINUTES,
                EFFECT_MINIMUM_MINUTES, PROVISIONAL_MAX_CAUSES, MINIMUM_GOALS_FOR_ACTION_CAUSE,
                PROVISIONAL_PRIORITY);
    }

    private static Map<Role, Integer> referenceFormationMen() {
        Map<Role, Integer> men = new EnumMap<>(Role.class);
        men.put(Role.DEFENDER, REFERENCE_DEFENDERS);
        men.put(Role.MIDFIELDER, REFERENCE_MIDFIELDERS);
        men.put(Role.FORWARD, REFERENCE_FORWARDS);
        return men;
    }

    private static Map<IndicatorGap, SeverityThresholds> measuredThresholds() {
        Map<IndicatorGap, SeverityThresholds> thresholds = new EnumMap<>(IndicatorGap.class);
        assign(thresholds, IndicatorGap.MEN_DEFENCE, 0.2702, 0.4997, 0.8251);
        assign(thresholds, IndicatorGap.MEN_MIDFIELD, 0.1373, 0.246, 0.5474);
        assign(thresholds, IndicatorGap.MEN_ATTACK, 0.2702, 0.4997, 0.8251);
        assign(thresholds, IndicatorGap.QUALITY_DEFENCE, 18.2485, 20.7944, 24.4551);
        assign(thresholds, IndicatorGap.QUALITY_MIDFIELD, 18.0476, 20.6527, 24.1905);
        assign(thresholds, IndicatorGap.QUALITY_ATTACK, 18.2485, 20.7944, 24.4551);
        assign(thresholds, IndicatorGap.DUELS_DEFENCE, 0.381, 0.4359, 0.5417);
        assign(thresholds, IndicatorGap.DUELS_MIDFIELD, 0.2982, 0.3585, 0.45);
        assign(thresholds, IndicatorGap.DUELS_ATTACK, 0.381, 0.4359, 0.5417);
        assign(thresholds, IndicatorGap.POSSESSION_DEFENCE, 0.2951, 0.3273, 0.3916);
        assign(thresholds, IndicatorGap.POSSESSION_MIDFIELD, 0.1461, 0.1711, 0.2236);
        assign(thresholds, IndicatorGap.POSSESSION_ATTACK, 0.2951, 0.3273, 0.3916);
        assign(thresholds, IndicatorGap.XG_TOTAL, 2.2234, 2.6987, 3.5435);
        assign(thresholds, IndicatorGap.XG_COUNTER_ATTACK, 0.1364, 0.1437, 0.265);
        assign(thresholds, IndicatorGap.XG_SET_PIECE, 0.9354, 1.058, 1.7668);
        assign(thresholds, IndicatorGap.XG_HEADER_FROM_PLAY, 0.2501, 0.2813, 0.3814);
        assign(thresholds, IndicatorGap.LUCK, 2.5016, 2.997, 4.0417);
        assign(thresholds, IndicatorGap.STYLE_ADVANTAGE, 0.06, 0.09, 0.18);
        assign(thresholds, IndicatorGap.EFFECT_DISMISSAL, 0.5027, 0.6294, 0.9234);
        assign(thresholds, IndicatorGap.EFFECT_INJURY, 0.4938, 0.6179, 0.9036);
        assign(thresholds, IndicatorGap.EFFECT_STYLE_CHANGE, 0.5275, 0.6722, 0.9315);
        return thresholds;
    }

    private static void assign(Map<IndicatorGap, SeverityThresholds> thresholds, IndicatorGap gap,
            double moderate, double strong, double extreme) {
        SeverityThresholds values = new SeverityThresholds(moderate, strong, extreme);
        thresholds.put(gap, values);
    }

    private static StyleAdvantages measuredStyleAdvantages() {
        Map<PlayStyle, Map<PlayStyle, Double>> table = new EnumMap<>(PlayStyle.class);
        Map<PlayStyle, Double> balancedRow = styleRow(0.0, 0.008, 0.009, -0.071, 0.044, 1.169);
        Map<PlayStyle, Double> attackingRow = styleRow(-0.008, 0.0, -0.003, -0.094, 0.03, 1.204);
        Map<PlayStyle, Double> defensiveRow = styleRow(-0.009, 0.003, 0.0, -0.068, 0.045, 1.08);
        Map<PlayStyle, Double> possessionRow = styleRow(0.071, 0.094, 0.068, 0.0, 0.186, 1.236);
        Map<PlayStyle, Double> counterAttackRow = styleRow(-0.044, -0.03, -0.045, -0.186, 0.0, 1.078);
        Map<PlayStyle, Double> precautionRow = styleRow(-1.169, -1.204, -1.08, -1.236, -1.078, 0.0);
        table.put(PlayStyle.BALANCED, balancedRow);
        table.put(PlayStyle.ATTACKING, attackingRow);
        table.put(PlayStyle.DEFENSIVE, defensiveRow);
        table.put(PlayStyle.POSSESSION, possessionRow);
        table.put(PlayStyle.COUNTER_ATTACK, counterAttackRow);
        table.put(PlayStyle.PRECAUTION, precautionRow);
        return new StyleAdvantages(table);
    }

    private static Map<PlayStyle, Double> styleRow(double againstBalanced, double againstAttacking,
            double againstDefensive, double againstPossession, double againstCounterAttack,
            double againstPrecaution) {
        Map<PlayStyle, Double> row = new EnumMap<>(PlayStyle.class);
        row.put(PlayStyle.BALANCED, againstBalanced);
        row.put(PlayStyle.ATTACKING, againstAttacking);
        row.put(PlayStyle.DEFENSIVE, againstDefensive);
        row.put(PlayStyle.POSSESSION, againstPossession);
        row.put(PlayStyle.COUNTER_ATTACK, againstCounterAttack);
        row.put(PlayStyle.PRECAUTION, againstPrecaution);
        return row;
    }

    private static void requirePositiveMen(Map<Role, Integer> referenceMen) {
        referenceMen.forEach(AnalysisConfig::requirePositiveMenOf);
    }

    private static void requirePositiveMenOf(Role sector, int men) {
        if (men < 1) {
            throw new IllegalArgumentException("reference men of " + sector + " must be at least 1, was " + men);
        }
    }

    private static void requireNotNegativeAndFinite(String name, double value) {
        boolean isNotNegativeAndFinite = value >= 0.0 && !Double.isInfinite(value);
        if (!isNotNegativeAndFinite) {
            throw new IllegalArgumentException(name + " must not be negative and must be finite, was " + value);
        }
    }

    private static void requireEffectWindows(int windowMinutes, int minimumMinutes) {
        if (minimumMinutes < 1) {
            throw new IllegalArgumentException("effect minimum minutes must be at least 1, was " + minimumMinutes);
        }
        if (windowMinutes < minimumMinutes) {
            throw new IllegalArgumentException("effect window minutes " + windowMinutes
                    + " must be at least the effect minimum minutes " + minimumMinutes);
        }
    }

    private static void requireAtLeastOneCause(int maxCauses) {
        if (maxCauses < 1) {
            throw new IllegalArgumentException("max causes must be at least 1, was " + maxCauses);
        }
    }

    private static void requireAtLeastOneGoal(int minimumGoals) {
        if (minimumGoals < 1) {
            throw new IllegalArgumentException(
                    "minimum goals for an action cause must be at least 1, was " + minimumGoals);
        }
    }

    private static void requireEveryCauseKindOnce(List<CauseKind> priority) {
        Set<CauseKind> distinct = EnumSet.noneOf(CauseKind.class);
        distinct.addAll(priority);
        boolean isEveryKindOnce = priority.size() == CauseKind.values().length
                && distinct.size() == CauseKind.values().length;
        if (!isEveryKindOnce) {
            throw new IllegalArgumentException("priority must list every cause kind exactly once, was "
                    + priority);
        }
    }
}
