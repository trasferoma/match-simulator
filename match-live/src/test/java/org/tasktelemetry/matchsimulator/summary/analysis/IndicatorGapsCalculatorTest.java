package org.tasktelemetry.matchsimulator.summary.analysis;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.team.PlayStyle;
import org.tasktelemetry.matchsimulator.engine.team.Role;

class IndicatorGapsCalculatorTest {

    private static final double TOLERANCE = 1e-9;
    private static final double BALANCED_AGAINST_ATTACKING = 0.25;

    private final IndicatorGapsCalculator calculator = new IndicatorGapsCalculator(styleAdvantages(),
            AnalysisConfig.defaults().referenceMen());
    private final MatchIndicators indicators = new MatchIndicators(
            sideAtLevel(4, 3, PlayStyle.ATTACKING, List.of()), sideAtLevel(3, 1, PlayStyle.BALANCED, List.of()));

    @Test
    void everySectorGapIsTheValueOfASectorOfTheSideSeenMinusTheValueOfTheSectorFacingItOnTheOtherSide() {
        IndicatorGaps gaps = calculator.gapsSeenBy(indicators, MatchSide.HOME);

        assertThat(gaps.viewpoint()).isEqualTo(MatchSide.HOME);
        assertGap(gaps, IndicatorGap.MEN_DEFENCE, (4 - 4) - (9 - 2));
        assertGap(gaps, IndicatorGap.MEN_MIDFIELD, (8 - 4) - (6 - 4));
        assertGap(gaps, IndicatorGap.MEN_ATTACK, (12 - 2) - (3 - 4));
        assertGap(gaps, IndicatorGap.QUALITY_DEFENCE, 40 - 90);
        assertGap(gaps, IndicatorGap.QUALITY_MIDFIELD, 80 - 60);
        assertGap(gaps, IndicatorGap.QUALITY_ATTACK, 120 - 30);
        assertGap(gaps, IndicatorGap.DUELS_DEFENCE, 0.04 - 0.09);
        assertGap(gaps, IndicatorGap.DUELS_MIDFIELD, 0.08 - 0.06);
        assertGap(gaps, IndicatorGap.DUELS_ATTACK, 0.12 - 0.03);
        assertGap(gaps, IndicatorGap.POSSESSION_DEFENCE, 0.08 - 0.18);
        assertGap(gaps, IndicatorGap.POSSESSION_MIDFIELD, 0.16 - 0.12);
        assertGap(gaps, IndicatorGap.POSSESSION_ATTACK, 0.24 - 0.06);
    }

    @Test
    void theMenGapsOfTwoReferenceFormationsAreAllZero() {
        MatchIndicators match = new MatchIndicators(sideWithMen(4, 4, 2), sideWithMen(4, 4, 2));

        IndicatorGaps gaps = calculator.gapsSeenBy(match, MatchSide.HOME);

        assertGap(gaps, IndicatorGap.MEN_DEFENCE, 0);
        assertGap(gaps, IndicatorGap.MEN_MIDFIELD, 0);
        assertGap(gaps, IndicatorGap.MEN_ATTACK, 0);
    }

    @Test
    void theMenGapsMeasureEachSideAgainstTheReferenceFormationInTheSectorsFacingEachOther() {
        MatchIndicators match = new MatchIndicators(sideWithMen(5, 3, 2), sideWithMen(3, 5, 2));

        IndicatorGaps gaps = calculator.gapsSeenBy(match, MatchSide.HOME);

        assertGap(gaps, IndicatorGap.MEN_DEFENCE, (5 - 4) - (2 - 2));
        assertGap(gaps, IndicatorGap.MEN_MIDFIELD, (3 - 4) - (5 - 4));
        assertGap(gaps, IndicatorGap.MEN_ATTACK, (2 - 2) - (3 - 4));
    }

    @Test
    void theExpectedGoalsGapsAreTheValueOfTheSideSeenMinusTheValueOfTheOtherSide() {
        IndicatorGaps gaps = calculator.gapsSeenBy(indicators, MatchSide.HOME);

        assertGap(gaps, IndicatorGap.XG_TOTAL, 0.1);
        assertGap(gaps, IndicatorGap.XG_COUNTER_ATTACK, 0.2);
        assertGap(gaps, IndicatorGap.XG_SET_PIECE, 0.3);
        assertGap(gaps, IndicatorGap.XG_HEADER_FROM_PLAY, 0.4);
    }

    @Test
    void defenceAndAttackDuelsOfTheSameMatchAreDifferentGapsBecauseTheyFaceDifferentSectors() {
        Map<Role, Double> homeDuels = duelsWon(0.70, 0.50, 0.45);
        Map<Role, Double> awayDuels = duelsWon(0.55, 0.50, 0.30);
        MatchIndicators match = new MatchIndicators(sideWithDuels(homeDuels), sideWithDuels(awayDuels));

        IndicatorGaps gaps = calculator.gapsSeenBy(match, MatchSide.HOME);

        assertGap(gaps, IndicatorGap.DUELS_DEFENCE, 0.70 - 0.30);
        assertGap(gaps, IndicatorGap.DUELS_ATTACK, 0.45 - 0.55);
    }

    @Test
    void luckIsTheGoalGapMinusTheExpectedGoalsGap() {
        IndicatorGaps gaps = calculator.gapsSeenBy(indicators, MatchSide.HOME);

        assertGap(gaps, IndicatorGap.LUCK, (3 - 1) - 0.1);
    }

    @Test
    void theStyleAdvantageIsTheTableValueOfTheDominantStyleOfTheSideSeenAgainstTheOther() {
        IndicatorGaps seenByHome = calculator.gapsSeenBy(indicators, MatchSide.HOME);
        IndicatorGaps seenByAway = calculator.gapsSeenBy(indicators, MatchSide.AWAY);

        assertGap(seenByHome, IndicatorGap.STYLE_ADVANTAGE, -BALANCED_AGAINST_ATTACKING);
        assertGap(seenByAway, IndicatorGap.STYLE_ADVANTAGE, BALANCED_AGAINST_ATTACKING);
    }

    @ParameterizedTest
    @EnumSource(value = IndicatorGap.class, names = { "EFFECT_.*", "MEN_.*", "QUALITY_.*", "DUELS_.*",
            "POSSESSION_.*" }, mode = EnumSource.Mode.MATCH_NONE)
    void swappingTheViewpointChangesTheSignOfTheGapAndNotItsSize(IndicatorGap indicator) {
        IndicatorGaps seenByHome = calculator.gapsSeenBy(indicators, MatchSide.HOME);
        IndicatorGaps seenByAway = calculator.gapsSeenBy(indicators, MatchSide.AWAY);

        assertThat(seenByHome.gap(indicator)).isNotZero();
        assertThat(seenByAway.gap(indicator)).isCloseTo(-seenByHome.gap(indicator), within(TOLERANCE));
    }

    @ParameterizedTest
    @CsvSource({"MEN_DEFENCE,MEN_ATTACK", "QUALITY_DEFENCE,QUALITY_ATTACK", "DUELS_DEFENCE,DUELS_ATTACK",
            "POSSESSION_DEFENCE,POSSESSION_ATTACK"})
    void swappingTheViewpointTurnsTheDefenceGapIntoTheOppositeOfTheAttackGapOfTheOtherSide(
            IndicatorGap defence, IndicatorGap attack) {
        IndicatorGaps seenByHome = calculator.gapsSeenBy(indicators, MatchSide.HOME);
        IndicatorGaps seenByAway = calculator.gapsSeenBy(indicators, MatchSide.AWAY);

        assertThat(seenByAway.gap(defence)).isCloseTo(-seenByHome.gap(attack), within(TOLERANCE));
        assertThat(seenByAway.gap(attack)).isCloseTo(-seenByHome.gap(defence), within(TOLERANCE));
    }

    @ParameterizedTest
    @CsvSource({"MEN_MIDFIELD", "QUALITY_MIDFIELD", "DUELS_MIDFIELD", "POSSESSION_MIDFIELD"})
    void swappingTheViewpointChangesTheSignOfTheMidfieldGapAndNotItsSize(IndicatorGap indicator) {
        IndicatorGaps seenByHome = calculator.gapsSeenBy(indicators, MatchSide.HOME);
        IndicatorGaps seenByAway = calculator.gapsSeenBy(indicators, MatchSide.AWAY);

        assertThat(seenByAway.gap(indicator)).isCloseTo(-seenByHome.gap(indicator), within(TOLERANCE));
    }

    @Test
    void theEffectsOfBothSidesAreListedByMinuteAndAreTheSameFromEitherViewpoint() {
        EventEffect homeDismissal = new EventEffect(CauseKind.DISMISSAL, MatchSide.HOME, 50, -0.2, -0.8, 15, 15,
                Optional.empty(), Optional.empty());
        EventEffect awayInjury = new EventEffect(CauseKind.INJURY, MatchSide.AWAY, 20, 0.1, 0.0, 15, 15,
                Optional.empty(), Optional.empty());
        MatchIndicators withEffects = new MatchIndicators(
                sideAtLevel(4, 3, PlayStyle.ATTACKING, List.of(homeDismissal)),
                sideAtLevel(3, 1, PlayStyle.BALANCED, List.of(awayInjury)));

        IndicatorGaps seenByHome = calculator.gapsSeenBy(withEffects, MatchSide.HOME);
        IndicatorGaps seenByAway = calculator.gapsSeenBy(withEffects, MatchSide.AWAY);

        assertThat(seenByHome.effects()).containsExactly(awayInjury, homeDismissal);
        assertThat(seenByAway.effects()).containsExactly(awayInjury, homeDismissal);
        assertThat(seenByHome.gap(IndicatorGap.EFFECT_DISMISSAL)).isZero();
    }

    private void assertGap(IndicatorGaps gaps, IndicatorGap indicator, double expected) {
        assertThat(gaps.gap(indicator)).as(indicator.name()).isCloseTo(expected, within(TOLERANCE));
    }

    private SideIndicators sideAtLevel(double level, int goals, PlayStyle style, List<EventEffect> effects) {
        Map<Role, Double> duels = bySector(level * 0.01);
        return sideOf(level, goals, style, effects, duels);
    }

    private SideIndicators sideWithDuels(Map<Role, Double> duels) {
        return sideOf(4, 0, PlayStyle.BALANCED, List.of(), duels);
    }

    private SideIndicators sideWithMen(double defenders, double midfielders, double forwards) {
        Map<Role, Double> men = duelsWon(defenders, midfielders, forwards);
        Map<Role, Double> duels = bySector(0.04);
        return sideOf(4, 0, PlayStyle.BALANCED, List.of(), men, duels);
    }

    private SideIndicators sideOf(double level, int goals, PlayStyle style, List<EventEffect> effects,
            Map<Role, Double> duels) {
        Map<Role, Double> men = bySector(level);
        return sideOf(level, goals, style, effects, men, duels);
    }

    private SideIndicators sideOf(double level, int goals, PlayStyle style, List<EventEffect> effects,
            Map<Role, Double> men, Map<Role, Double> duels) {
        Map<Role, Double> quality = bySector(level * 10);
        Map<Role, Double> possession = bySector(level * 0.02);
        Map<ChanceOrigin, Double> expectedGoalsByOrigin = expectedGoalsByOrigin(level);
        Map<ChanceOrigin, Integer> goalsByOrigin = goalsByOrigin(goals);
        return new SideIndicators(men, quality, duels, possession, level * 0.02, level * 0.1, goals, expectedGoalsByOrigin,
                goalsByOrigin, style, effects);
    }

    private Map<Role, Double> duelsWon(double defenders, double midfielders, double forwards) {
        Map<Role, Double> values = new EnumMap<>(Role.class);
        values.put(Role.DEFENDER, defenders);
        values.put(Role.MIDFIELDER, midfielders);
        values.put(Role.FORWARD, forwards);
        return values;
    }

    private Map<Role, Double> bySector(double unit) {
        Map<Role, Double> values = new EnumMap<>(Role.class);
        values.put(Role.DEFENDER, unit);
        values.put(Role.MIDFIELDER, unit * 2);
        values.put(Role.FORWARD, unit * 3);
        return values;
    }

    private Map<ChanceOrigin, Double> expectedGoalsByOrigin(double level) {
        Map<ChanceOrigin, Double> values = new EnumMap<>(ChanceOrigin.class);
        values.put(ChanceOrigin.COUNTER_ATTACK, level * 0.2);
        values.put(ChanceOrigin.SET_PIECE, level * 0.3);
        values.put(ChanceOrigin.HEADER_FROM_PLAY, level * 0.4);
        values.put(ChanceOrigin.OTHER, 0.0);
        return values;
    }

    private Map<ChanceOrigin, Integer> goalsByOrigin(int goals) {
        Map<ChanceOrigin, Integer> values = new EnumMap<>(ChanceOrigin.class);
        for (ChanceOrigin origin : ChanceOrigin.values()) {
            values.put(origin, 0);
        }
        values.put(ChanceOrigin.OTHER, goals);
        return values;
    }

    private static StyleAdvantages styleAdvantages() {
        Map<PlayStyle, Map<PlayStyle, Double>> table = new EnumMap<>(PlayStyle.class);
        for (PlayStyle first : PlayStyle.values()) {
            Map<PlayStyle, Double> row = new EnumMap<>(PlayStyle.class);
            for (PlayStyle against : PlayStyle.values()) {
                row.put(against, 0.0);
            }
            table.put(first, row);
        }
        table.get(PlayStyle.BALANCED).put(PlayStyle.ATTACKING, BALANCED_AGAINST_ATTACKING);
        table.get(PlayStyle.ATTACKING).put(PlayStyle.BALANCED, -BALANCED_AGAINST_ATTACKING);
        return new StyleAdvantages(table);
    }
}
