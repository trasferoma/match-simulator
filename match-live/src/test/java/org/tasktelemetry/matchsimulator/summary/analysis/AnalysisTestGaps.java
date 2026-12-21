package org.tasktelemetry.matchsimulator.summary.analysis;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.team.PlayStyle;
import org.tasktelemetry.matchsimulator.engine.team.Role;

public final class AnalysisTestGaps {

    private static final Map<Role, Integer> REFERENCE_MEN = AnalysisConfig.defaults().referenceMen();
    private static final double NEUTRAL_QUALITY = 60.0;
    private static final double NEUTRAL_SHARE = 0.5;
    private static final double NEUTRAL_EXPECTED_GOALS = 1.0;
    private static final List<Role> SECTORS = List.of(Role.DEFENDER, Role.MIDFIELDER, Role.FORWARD);

    private final MatchSide viewpoint;
    private final SideValues viewpointValues = new SideValues();
    private final SideValues opponentValues = new SideValues();
    private final List<EventEffect> effects = new ArrayList<>();
    private double styleAdvantage;

    private AnalysisTestGaps(MatchSide viewpoint) {
        this.viewpoint = viewpoint;
    }

    public static AnalysisTestGaps seenBy(MatchSide viewpoint) {
        return new AnalysisTestGaps(viewpoint);
    }

    public AnalysisTestGaps men(Role sector, double viewpointValue, double opponentValue) {
        viewpointValues.men.put(sector, viewpointValue);
        opponentValues.men.put(sector, opponentValue);
        return this;
    }

    AnalysisTestGaps quality(Role sector, double viewpointValue, double opponentValue) {
        viewpointValues.quality.put(sector, viewpointValue);
        opponentValues.quality.put(sector, opponentValue);
        return this;
    }

    public AnalysisTestGaps duelsWon(Role sector, double viewpointValue, double opponentValue) {
        viewpointValues.duelsWon.put(sector, viewpointValue);
        opponentValues.duelsWon.put(sector, opponentValue);
        return this;
    }

    public AnalysisTestGaps possession(Role sector, double viewpointValue, double opponentValue) {
        viewpointValues.possession.put(sector, viewpointValue);
        opponentValues.possession.put(sector, opponentValue);
        return this;
    }

    AnalysisTestGaps overallPossession(double viewpointValue, double opponentValue) {
        viewpointValues.overallPossession = viewpointValue;
        opponentValues.overallPossession = opponentValue;
        return this;
    }

    public AnalysisTestGaps expectedGoals(double viewpointValue, double opponentValue) {
        viewpointValues.expectedGoals = viewpointValue;
        opponentValues.expectedGoals = opponentValue;
        return this;
    }

    AnalysisTestGaps goals(int viewpointValue, int opponentValue) {
        viewpointValues.goals = viewpointValue;
        opponentValues.goals = opponentValue;
        return this;
    }

    AnalysisTestGaps originExpectedGoals(ChanceOrigin origin, double viewpointValue, double opponentValue) {
        viewpointValues.expectedGoalsByOrigin.put(origin, viewpointValue);
        opponentValues.expectedGoalsByOrigin.put(origin, opponentValue);
        return this;
    }

    AnalysisTestGaps originGoals(ChanceOrigin origin, int viewpointValue, int opponentValue) {
        viewpointValues.goalsByOrigin.put(origin, viewpointValue);
        opponentValues.goalsByOrigin.put(origin, opponentValue);
        return this;
    }

    AnalysisTestGaps styles(PlayStyle viewpointStyle, PlayStyle opponentStyle) {
        viewpointValues.dominantStyle = viewpointStyle;
        opponentValues.dominantStyle = opponentStyle;
        return this;
    }

    AnalysisTestGaps styleAdvantage(double advantageForViewpoint) {
        styleAdvantage = advantageForViewpoint;
        return this;
    }

    AnalysisTestGaps effect(EventEffect effect) {
        effects.add(effect);
        return this;
    }

    public IndicatorGaps gaps() {
        Map<IndicatorGap, Double> gaps = new EnumMap<>(IndicatorGap.class);
        putSectorGaps(gaps, Role.DEFENDER, IndicatorGap.MEN_DEFENCE, IndicatorGap.QUALITY_DEFENCE,
                IndicatorGap.DUELS_DEFENCE, IndicatorGap.POSSESSION_DEFENCE);
        putSectorGaps(gaps, Role.MIDFIELDER, IndicatorGap.MEN_MIDFIELD, IndicatorGap.QUALITY_MIDFIELD,
                IndicatorGap.DUELS_MIDFIELD, IndicatorGap.POSSESSION_MIDFIELD);
        putSectorGaps(gaps, Role.FORWARD, IndicatorGap.MEN_ATTACK, IndicatorGap.QUALITY_ATTACK,
                IndicatorGap.DUELS_ATTACK, IndicatorGap.POSSESSION_ATTACK);
        putExpectedGoalsGaps(gaps);
        return new IndicatorGaps(viewpoint, gaps, effects);
    }

    public MatchIndicators indicators() {
        SideIndicators viewpointIndicators = viewpointValues.toIndicators();
        SideIndicators opponentIndicators = opponentValues.toIndicators();
        if (viewpoint == MatchSide.HOME) {
            return new MatchIndicators(viewpointIndicators, opponentIndicators);
        }
        return new MatchIndicators(opponentIndicators, viewpointIndicators);
    }

    private void putSectorGaps(Map<IndicatorGap, Double> gaps, Role sector, IndicatorGap men,
            IndicatorGap quality, IndicatorGap duels, IndicatorGap possession) {
        Role opposingSector = OpposingSector.of(sector);
        double viewpointExcess = viewpointValues.men.get(sector) - REFERENCE_MEN.get(sector);
        double opponentExcess = opponentValues.men.get(opposingSector) - REFERENCE_MEN.get(opposingSector);
        gaps.put(men, viewpointExcess - opponentExcess);
        gaps.put(quality, viewpointValues.quality.get(sector) - opponentValues.quality.get(opposingSector));
        gaps.put(duels, viewpointValues.duelsWon.get(sector) - opponentValues.duelsWon.get(opposingSector));
        gaps.put(possession,
                viewpointValues.possession.get(sector) - opponentValues.possession.get(opposingSector));
    }

    private void putExpectedGoalsGaps(Map<IndicatorGap, Double> gaps) {
        double expectedGoalsGap = viewpointValues.expectedGoals - opponentValues.expectedGoals;
        double goalsGap = viewpointValues.goals - opponentValues.goals;
        gaps.put(IndicatorGap.XG_TOTAL, expectedGoalsGap);
        gaps.put(IndicatorGap.LUCK, goalsGap - expectedGoalsGap);
        gaps.put(IndicatorGap.XG_COUNTER_ATTACK, originGap(ChanceOrigin.COUNTER_ATTACK));
        gaps.put(IndicatorGap.XG_SET_PIECE, originGap(ChanceOrigin.SET_PIECE));
        gaps.put(IndicatorGap.XG_HEADER_FROM_PLAY, originGap(ChanceOrigin.HEADER_FROM_PLAY));
        gaps.put(IndicatorGap.STYLE_ADVANTAGE, styleAdvantage);
    }

    private double originGap(ChanceOrigin origin) {
        return viewpointValues.expectedGoalsByOrigin.get(origin) - opponentValues.expectedGoalsByOrigin.get(origin);
    }

    private static final class SideValues {

        private final Map<Role, Double> men = referenceMenAsValues();
        private final Map<Role, Double> quality = sectorValues(NEUTRAL_QUALITY);
        private final Map<Role, Double> duelsWon = sectorValues(NEUTRAL_SHARE);
        private final Map<Role, Double> possession = sectorValues(NEUTRAL_SHARE);
        private final Map<ChanceOrigin, Double> expectedGoalsByOrigin = originValues(0.0);
        private final Map<ChanceOrigin, Integer> goalsByOrigin = originGoalValues();
        private double overallPossession = NEUTRAL_SHARE;
        private double expectedGoals = NEUTRAL_EXPECTED_GOALS;
        private int goals;
        private PlayStyle dominantStyle = PlayStyle.BALANCED;

        SideIndicators toIndicators() {
            return new SideIndicators(men, quality, duelsWon, possession, overallPossession, expectedGoals,
                    goals, expectedGoalsByOrigin, goalsByOrigin, dominantStyle, List.of());
        }

        private static Map<Role, Double> referenceMenAsValues() {
            Map<Role, Double> values = new EnumMap<>(Role.class);
            for (Role sector : SECTORS) {
                values.put(sector, (double) REFERENCE_MEN.get(sector));
            }
            return values;
        }

        private static Map<Role, Double> sectorValues(double value) {
            Map<Role, Double> values = new EnumMap<>(Role.class);
            for (Role sector : SECTORS) {
                values.put(sector, value);
            }
            return values;
        }

        private static Map<ChanceOrigin, Double> originValues(double value) {
            Map<ChanceOrigin, Double> values = new EnumMap<>(ChanceOrigin.class);
            for (ChanceOrigin origin : ChanceOrigin.values()) {
                values.put(origin, value);
            }
            return values;
        }

        private static Map<ChanceOrigin, Integer> originGoalValues() {
            Map<ChanceOrigin, Integer> values = new EnumMap<>(ChanceOrigin.class);
            for (ChanceOrigin origin : ChanceOrigin.values()) {
                values.put(origin, 0);
            }
            return values;
        }
    }
}
