package org.tasktelemetry.matchsimulator.summary.analysis;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.function.ToDoubleFunction;

import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.team.PlayStyle;
import org.tasktelemetry.matchsimulator.engine.team.Role;

public final class IndicatorGapsCalculator {

    private final StyleAdvantages styleAdvantages;

    private final Map<Role, Integer> referenceMen;

    public IndicatorGapsCalculator(StyleAdvantages styleAdvantages, Map<Role, Integer> referenceMen) {
        this.styleAdvantages = Objects.requireNonNull(styleAdvantages, "style advantages must not be null");
        this.referenceMen = Objects.requireNonNull(referenceMen, "reference men must not be null");
    }

    public IndicatorGaps gapsSeenBy(MatchIndicators indicators, MatchSide viewpoint) {
        Objects.requireNonNull(indicators, "indicators must not be null");
        Objects.requireNonNull(viewpoint, "viewpoint must not be null");
        SideIndicators seen = indicators.of(viewpoint);
        MatchSide opponent = viewpoint.opposite();
        SideIndicators other = indicators.of(opponent);
        Map<IndicatorGap, Double> gaps = new EnumMap<>(IndicatorGap.class);
        addSectorGaps(gaps, seen, other);
        addExpectedGoalsGaps(gaps, seen, other);
        addLuckGap(gaps, seen, other);
        addStyleAdvantageGap(gaps, seen, other);
        List<EventEffect> effects = effectsOfBothSides(indicators);
        return new IndicatorGaps(viewpoint, gaps, effects);
    }

    private void addSectorGaps(Map<IndicatorGap, Double> gaps, SideIndicators seen, SideIndicators other) {
        putMenGap(gaps, IndicatorGap.MEN_DEFENCE, Role.DEFENDER, seen, other);
        putMenGap(gaps, IndicatorGap.MEN_MIDFIELD, Role.MIDFIELDER, seen, other);
        putMenGap(gaps, IndicatorGap.MEN_ATTACK, Role.FORWARD, seen, other);
        putSectorGap(gaps, IndicatorGap.QUALITY_DEFENCE, Role.DEFENDER, SideIndicators::averageQuality, seen,
                other);
        putSectorGap(gaps, IndicatorGap.QUALITY_MIDFIELD, Role.MIDFIELDER, SideIndicators::averageQuality, seen,
                other);
        putSectorGap(gaps, IndicatorGap.QUALITY_ATTACK, Role.FORWARD, SideIndicators::averageQuality, seen,
                other);
        putSectorGap(gaps, IndicatorGap.DUELS_DEFENCE, Role.DEFENDER, SideIndicators::duelsWonShare, seen, other);
        putSectorGap(gaps, IndicatorGap.DUELS_MIDFIELD, Role.MIDFIELDER, SideIndicators::duelsWonShare, seen,
                other);
        putSectorGap(gaps, IndicatorGap.DUELS_ATTACK, Role.FORWARD, SideIndicators::duelsWonShare, seen, other);
        putSectorGap(gaps, IndicatorGap.POSSESSION_DEFENCE, Role.DEFENDER, SideIndicators::possessionShare, seen,
                other);
        putSectorGap(gaps, IndicatorGap.POSSESSION_MIDFIELD, Role.MIDFIELDER, SideIndicators::possessionShare,
                seen, other);
        putSectorGap(gaps, IndicatorGap.POSSESSION_ATTACK, Role.FORWARD, SideIndicators::possessionShare, seen,
                other);
    }

    private void putMenGap(Map<IndicatorGap, Double> gaps, IndicatorGap indicator, Role sector,
            SideIndicators seen, SideIndicators other) {
        Role opposingSector = OpposingSector.of(sector);
        double seenExcess = seen.averageMen().get(sector) - referenceMen.get(sector);
        double otherExcess = other.averageMen().get(opposingSector) - referenceMen.get(opposingSector);
        gaps.put(indicator, seenExcess - otherExcess);
    }

    private void putSectorGap(Map<IndicatorGap, Double> gaps, IndicatorGap indicator, Role sector,
            Function<SideIndicators, Map<Role, Double>> measure, SideIndicators seen, SideIndicators other) {
        Role opposingSector = OpposingSector.of(sector);
        double seenValue = measure.apply(seen).get(sector);
        double otherValue = measure.apply(other).get(opposingSector);
        gaps.put(indicator, seenValue - otherValue);
    }

    private void addExpectedGoalsGaps(Map<IndicatorGap, Double> gaps, SideIndicators seen, SideIndicators other) {
        put(gaps, IndicatorGap.XG_TOTAL, seen, other, SideIndicators::expectedGoals);
        put(gaps, IndicatorGap.XG_COUNTER_ATTACK, seen, other,
                side -> side.expectedGoalsByOrigin().get(ChanceOrigin.COUNTER_ATTACK));
        put(gaps, IndicatorGap.XG_SET_PIECE, seen, other,
                side -> side.expectedGoalsByOrigin().get(ChanceOrigin.SET_PIECE));
        put(gaps, IndicatorGap.XG_HEADER_FROM_PLAY, seen, other,
                side -> side.expectedGoalsByOrigin().get(ChanceOrigin.HEADER_FROM_PLAY));
    }

    private void addLuckGap(Map<IndicatorGap, Double> gaps, SideIndicators seen, SideIndicators other) {
        double goalGap = seen.goals() - other.goals();
        double expectedGoalsGap = seen.expectedGoals() - other.expectedGoals();
        gaps.put(IndicatorGap.LUCK, goalGap - expectedGoalsGap);
    }

    private void addStyleAdvantageGap(Map<IndicatorGap, Double> gaps, SideIndicators seen, SideIndicators other) {
        PlayStyle seenStyle = seen.dominantStyle();
        PlayStyle otherStyle = other.dominantStyle();
        double advantage = styleAdvantages.of(seenStyle, otherStyle);
        gaps.put(IndicatorGap.STYLE_ADVANTAGE, advantage);
    }

    private void put(Map<IndicatorGap, Double> gaps, IndicatorGap indicator, SideIndicators seen,
            SideIndicators other, ToDoubleFunction<SideIndicators> valueOf) {
        double seenValue = valueOf.applyAsDouble(seen);
        double otherValue = valueOf.applyAsDouble(other);
        gaps.put(indicator, seenValue - otherValue);
    }

    private List<EventEffect> effectsOfBothSides(MatchIndicators indicators) {
        List<EventEffect> effects = new ArrayList<>(indicators.home().effects());
        effects.addAll(indicators.away().effects());
        Comparator<EventEffect> byMinute = Comparator.comparingInt(EventEffect::minute);
        effects.sort(byMinute);
        return effects;
    }
}
