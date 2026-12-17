package org.tasktelemetry.matchsimulator.summary.analysis;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.event.EventType;
import org.tasktelemetry.matchsimulator.engine.event.MatchEvent;
import org.tasktelemetry.matchsimulator.engine.event.ShotKind;
import org.tasktelemetry.matchsimulator.engine.event.ShotProfile;
import org.tasktelemetry.matchsimulator.engine.event.ShotQuality;
import org.tasktelemetry.matchsimulator.engine.pitch.ZoneRole;
import org.tasktelemetry.matchsimulator.engine.state.MatchPeriod;
import org.tasktelemetry.matchsimulator.engine.state.PlayPhase;
import org.tasktelemetry.matchsimulator.engine.team.PlayStyle;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.engine.team.Team;

class MatchIndicatorsCalculatorTest {

    private static final double TOLERANCE = 1e-9;

    private final MatchIndicatorsCalculator calculator = new MatchIndicatorsCalculator(AnalysisConfig.defaults());
    private final Team home = AnalysisTestEvents.team("H", PlayStyle.BALANCED);
    private final Team away = AnalysisTestEvents.team("A", PlayStyle.BALANCED);
    private final AnalysisTestEvents events = new AnalysisTestEvents();

    @Test
    void menAndQualityPerSectorAreAveragedOverThePlayedTimeAfterADismissalAndASubstitution() {
        Player defender = AnalysisTestEvents.starter(home, Role.DEFENDER, 0);
        Player midfielder = AnalysisTestEvents.starter(home, Role.MIDFIELDER, 0);
        Player benchForward = AnalysisTestEvents.benchPlayer(home, Role.FORWARD);
        events.elapse(600)
                .incident(EventType.RED_CARD, MatchSide.HOME, defender)
                .elapse(300)
                .substitution(MatchSide.HOME, midfielder, benchForward, Role.FORWARD)
                .elapse(100);

        SideIndicators indicators = calculate().home();

        assertThat(indicators.averageMen().get(Role.DEFENDER)).isCloseTo(3.6, within(TOLERANCE));
        assertThat(indicators.averageMen().get(Role.MIDFIELDER)).isCloseTo(3.9, within(TOLERANCE));
        assertThat(indicators.averageMen().get(Role.FORWARD)).isCloseTo(2.1, within(TOLERANCE));
        assertThat(indicators.averageQuality().get(Role.DEFENDER)).isCloseTo(50.0, within(TOLERANCE));
        assertThat(indicators.averageQuality().get(Role.MIDFIELDER)).isCloseTo(50.0, within(TOLERANCE));
        assertThat(indicators.averageQuality().get(Role.FORWARD)).isCloseTo(51.0, within(TOLERANCE));
    }

    @Test
    void aSectorWithNobodyForTheWholeMatchHasZeroMenAndZeroQuality() {
        Player firstForward = AnalysisTestEvents.starter(home, Role.FORWARD, 0);
        Player secondForward = AnalysisTestEvents.starter(home, Role.FORWARD, 1);
        events.incident(EventType.RED_CARD, MatchSide.HOME, firstForward)
                .incident(EventType.RED_CARD, MatchSide.HOME, secondForward)
                .elapse(600);

        SideIndicators indicators = calculate().home();

        assertThat(indicators.averageMen().get(Role.FORWARD)).isZero();
        assertThat(indicators.averageQuality().get(Role.FORWARD)).isZero();
    }

    @Test
    void duelsWonAreCountedPerSectorSeenByEachSideWithTheWinnerOfTacklesAndInterceptionsBeingTheDefender() {
        addOrientedDuelsAndPossession();

        MatchIndicators indicators = calculate();

        assertThat(indicators.home().duelsWonShare().get(Role.FORWARD)).isCloseTo(1.0 / 3.0, within(TOLERANCE));
        assertThat(indicators.away().duelsWonShare().get(Role.DEFENDER)).isCloseTo(2.0 / 3.0, within(TOLERANCE));
        assertThat(indicators.home().duelsWonShare().get(Role.MIDFIELDER)).isZero();
        assertThat(indicators.away().duelsWonShare().get(Role.MIDFIELDER)).isEqualTo(1.0);
        assertThat(indicators.home().duelsWonShare().get(Role.DEFENDER)).isEqualTo(0.5);
        assertThat(indicators.away().duelsWonShare().get(Role.FORWARD)).isEqualTo(0.5);
    }

    @Test
    void possessionIsTheShareOfSecondsOfTheSideAmongTheSecondsPlayedInTheZonesOfTheSectorSeenByThatSide() {
        addOrientedDuelsAndPossession();

        MatchIndicators indicators = calculate();

        assertThat(indicators.home().possessionShare().get(Role.FORWARD)).isCloseTo(0.6, within(TOLERANCE));
        assertThat(indicators.away().possessionShare().get(Role.DEFENDER)).isCloseTo(0.4, within(TOLERANCE));
        assertThat(indicators.home().possessionShare().get(Role.MIDFIELDER)).isEqualTo(1.0);
        assertThat(indicators.away().possessionShare().get(Role.MIDFIELDER)).isZero();
        assertThat(indicators.home().possessionShare().get(Role.DEFENDER)).isEqualTo(0.5);
        assertThat(indicators.away().possessionShare().get(Role.FORWARD)).isEqualTo(0.5);
    }

    @Test
    void overallPossessionSplitsTheSecondsOfTheMatchBetweenTheTwoSidesWithoutTheShootout() {
        events.possession(MatchSide.HOME, ZoneRole.ATTACKING_THIRD, 30)
                .possession(MatchSide.AWAY, ZoneRole.MIDFIELD, 10)
                .shootoutKick(MatchSide.AWAY);

        MatchIndicators indicators = calculate();

        assertThat(indicators.home().overallPossessionShare()).isCloseTo(0.75, within(TOLERANCE));
        assertThat(indicators.away().overallPossessionShare()).isCloseTo(0.25, within(TOLERANCE));
    }

    @Test
    void overallPossessionIsEvenWhenNoEventCountsForPossession() {
        MatchIndicators indicators = calculate();

        assertThat(indicators.home().overallPossessionShare()).isEqualTo(0.5);
    }

    @Test
    void aStyleChangeEffectCarriesTheStyleBeforeAndAfterWhileOtherEffectsCarryNone() {
        events.elapse(600)
                .shot(MatchSide.AWAY, 0.30)
                .styleChange(MatchSide.AWAY, PlayStyle.DEFENSIVE, PlayStyle.ATTACKING)
                .elapse(600);

        EventEffect effect = calculate().away().effects().get(0);

        assertThat(effect.previousStyle()).contains(PlayStyle.DEFENSIVE);
        assertThat(effect.newStyle()).contains(PlayStyle.ATTACKING);
    }

    @ParameterizedTest
    @CsvSource({
            "BUILD_UP, FOOT, false, OTHER",
            "BUILD_UP, HEADER, false, HEADER_FROM_PLAY",
            "COUNTER_ATTACK, FOOT, false, COUNTER_ATTACK",
            "COUNTER_ATTACK, HEADER, false, COUNTER_ATTACK",
            "SET_PIECE, HEADER, false, SET_PIECE",
            "SET_PIECE, DIRECT_FREE_KICK, false, SET_PIECE",
            "BUILD_UP, FOOT, true, SET_PIECE"
    })
    void aGoalIsAttributedToTheOriginOfTheChanceAndTheOtherOriginsStayAtZero(PlayPhase phase, ShotKind kind,
            boolean penalty, ChanceOrigin expectedOrigin) {
        ShotProfile profile = profileOf(kind, penalty);
        events.shot(EventType.GOAL, MatchSide.HOME, profile, phase);

        SideIndicators indicators = calculate().home();

        assertThat(indicators.expectedGoalsByOrigin().get(expectedOrigin)).isCloseTo(0.30, within(TOLERANCE));
        assertThat(indicators.goalsByOrigin().get(expectedOrigin)).isEqualTo(1);
        assertThat(indicators.expectedGoals()).isCloseTo(0.30, within(TOLERANCE));
        assertThat(indicators.goals()).isEqualTo(1);
    }

    @Test
    void everyShotAddsItsExpectedGoalsToTheSideThatShotButOnlyGoalsAreCountedAsGoals() {
        ShotProfile smallChance = ShotProfile.ofShot(0.10, ShotKind.FOOT, ShotQuality.ATTEMPT);
        ShotProfile bigChance = ShotProfile.ofShot(0.40, ShotKind.FOOT, ShotQuality.BIG_CHANCE);
        events.shot(EventType.SHOT_SAVED, MatchSide.HOME, bigChance, PlayPhase.BUILD_UP)
                .shot(EventType.SHOT_BLOCKED, MatchSide.HOME, smallChance, PlayPhase.BUILD_UP)
                .shot(EventType.GOAL, MatchSide.HOME, smallChance, PlayPhase.BUILD_UP)
                .shot(MatchSide.AWAY, 0.25);

        MatchIndicators indicators = calculate();

        assertThat(indicators.home().expectedGoals()).isCloseTo(0.60, within(TOLERANCE));
        assertThat(indicators.home().goals()).isEqualTo(1);
        assertThat(indicators.away().expectedGoals()).isCloseTo(0.25, within(TOLERANCE));
        assertThat(indicators.away().goals()).isZero();
    }

    @Test
    void theGapBeforeAndAfterADismissalIsMeasuredOnTheWindowSeenByTheSideThatSufferedIt() {
        Player defender = AnalysisTestEvents.starter(home, Role.DEFENDER, 0);
        events.elapse(300)
                .shot(MatchSide.AWAY, 0.90)
                .elapse(900)
                .shot(MatchSide.HOME, 0.10)
                .elapse(300)
                .shot(MatchSide.AWAY, 0.40)
                .elapse(300)
                .incident(EventType.RED_CARD, MatchSide.HOME, defender)
                .shot(MatchSide.AWAY, 0.50)
                .elapse(450)
                .shot(MatchSide.HOME, 0.05)
                .elapse(450)
                .elapse(600)
                .shot(MatchSide.HOME, 0.70)
                .elapse(300);

        List<EventEffect> effects = calculate().home().effects();

        assertThat(effects).hasSize(1);
        EventEffect effect = effects.get(0);
        assertThat(effect.kind()).isEqualTo(CauseKind.DISMISSAL);
        assertThat(effect.affectedSide()).isEqualTo(MatchSide.HOME);
        assertThat(effect.minute()).isEqualTo(30);
        assertThat(effect.gapPer10Before()).isCloseTo(-0.20, within(TOLERANCE));
        assertThat(effect.gapPer10After()).isCloseTo(-0.30, within(TOLERANCE));
        assertThat(effect.minutesMeasuredBefore()).isEqualTo(15);
        assertThat(effect.minutesMeasuredAfter()).isEqualTo(15);
    }

    @Test
    void theWindowIsCutWhereTheMatchEndsAndTheGapIsRescaledToTenMinutes() {
        Player defender = AnalysisTestEvents.starter(home, Role.DEFENDER, 0);
        events.elapse(600)
                .shot(MatchSide.AWAY, 0.20)
                .incident(EventType.RED_CARD, MatchSide.HOME, defender)
                .shot(MatchSide.AWAY, 0.30)
                .elapse(800);

        EventEffect effect = calculate().home().effects().get(0);

        assertThat(effect.gapPer10Before()).isCloseTo(-0.20, within(TOLERANCE));
        assertThat(effect.gapPer10After()).isCloseTo(-0.225, within(TOLERANCE));
        assertThat(effect.minutesMeasuredBefore()).isEqualTo(10);
        assertThat(effect.minutesMeasuredAfter()).isEqualTo(13);
    }

    @ParameterizedTest
    @CsvSource({
            "599, 1200, false",
            "600, 1200, true",
            "1200, 599, false",
            "1200, 600, true"
    })
    void anEventIsMeasuredOnlyWhenBothSidesOfItHaveAtLeastTheMinimumMinutes(int secondsBefore, int secondsAfter,
            boolean isMeasured) {
        Player defender = AnalysisTestEvents.starter(home, Role.DEFENDER, 0);
        events.elapse(secondsBefore)
                .incident(EventType.RED_CARD, MatchSide.HOME, defender)
                .elapse(secondsAfter);

        List<EventEffect> effects = calculate().home().effects();

        assertThat(effects.isEmpty()).isEqualTo(!isMeasured);
    }

    @ParameterizedTest
    @EnumSource(value = EventType.class, names = {"RED_CARD", "SECOND_YELLOW_CARD", "INJURY", "STYLE_CHANGED"})
    void everyKindOfMeasuredEventIsAttributedToTheSideThatSufferedItOrChangedStyle(EventType type) {
        Player defender = AnalysisTestEvents.starter(away, Role.DEFENDER, 0);
        events.elapse(600)
                .shot(MatchSide.AWAY, 0.30);
        addMeasuredEvent(type, defender);
        events.elapse(600);

        MatchIndicators indicators = calculate();

        assertThat(indicators.home().effects()).isEmpty();
        assertThat(indicators.away().effects()).hasSize(1);
        EventEffect effect = indicators.away().effects().get(0);
        assertThat(effect.kind()).isEqualTo(expectedKindOf(type));
        assertThat(effect.affectedSide()).isEqualTo(MatchSide.AWAY);
        assertThat(effect.gapPer10Before()).isCloseTo(0.30, within(TOLERANCE));
        assertThat(effect.gapPer10After()).isZero();
    }

    @Test
    void extraTimeIsPlayedTimeWhileTheShootoutKicksAreNotCountedInAnyIndicator() {
        Player defender = AnalysisTestEvents.starter(home, Role.DEFENDER, 0);
        events.possession(MatchSide.HOME, ZoneRole.MIDFIELD, 300)
                .incident(EventType.RED_CARD, MatchSide.HOME, defender)
                .during(MatchPeriod.EXTRA_TIME_FIRST_HALF)
                .possession(MatchSide.AWAY, ZoneRole.MIDFIELD, 100)
                .shootoutKick(MatchSide.HOME);

        MatchIndicators indicators = calculate();

        assertThat(indicators.home().possessionShare().get(Role.MIDFIELDER)).isCloseTo(0.75, within(TOLERANCE));
        assertThat(indicators.away().possessionShare().get(Role.MIDFIELDER)).isCloseTo(0.25, within(TOLERANCE));
        assertThat(indicators.home().averageMen().get(Role.DEFENDER)).isCloseTo(3.75, within(TOLERANCE));
    }

    @ParameterizedTest
    @CsvSource({
            "BALANCED, ATTACKING, 600, 900, ATTACKING",
            "BALANCED, ATTACKING, 900, 600, BALANCED",
            "ATTACKING, BALANCED, 600, 600, BALANCED",
            "DEFENSIVE, POSSESSION, 600, 600, DEFENSIVE"
    })
    void theDominantStyleIsTheOneInForceForTheLongestTimeAndTheFirstInOrderOnATie(PlayStyle startingStyle,
            PlayStyle newStyle, int secondsBefore, int secondsAfter, PlayStyle expected) {
        Team styled = AnalysisTestEvents.team("S", startingStyle);
        events.elapse(secondsBefore)
                .styleChange(MatchSide.HOME, startingStyle, newStyle)
                .elapse(secondsAfter);

        PlayStyle dominant = calculator.calculate(events.list(), styled, away).home().dominantStyle();

        assertThat(dominant).isEqualTo(expected);
    }

    private MatchIndicators calculate() {
        List<MatchEvent> played = events.list();
        return calculator.calculate(played, home, away);
    }

    private void addOrientedDuelsAndPossession() {
        events.duel(EventType.PASS_COMPLETED, MatchSide.HOME, ZoneRole.ATTACKING_THIRD, 10)
                .duel(EventType.TACKLE, MatchSide.HOME, ZoneRole.ATTACKING_THIRD, 20)
                .duel(EventType.INTERCEPTION, MatchSide.HOME, ZoneRole.MIDFIELD, 30)
                .duel(EventType.DRIBBLE_COMPLETED, MatchSide.AWAY, ZoneRole.OWN_BOX, 40)
                .possession(MatchSide.HOME, ZoneRole.ATTACKING_THIRD, 30);
    }

    private void addMeasuredEvent(EventType type, Player player) {
        if (type == EventType.STYLE_CHANGED) {
            events.styleChange(MatchSide.AWAY, PlayStyle.BALANCED, PlayStyle.ATTACKING);
            return;
        }
        events.incident(type, MatchSide.AWAY, player);
    }

    private CauseKind expectedKindOf(EventType type) {
        return switch (type) {
            case RED_CARD, SECOND_YELLOW_CARD -> CauseKind.DISMISSAL;
            case INJURY -> CauseKind.INJURY;
            default -> CauseKind.STYLE_CHANGE;
        };
    }

    private ShotProfile profileOf(ShotKind kind, boolean penalty) {
        if (penalty) {
            return ShotProfile.ofPenalty(0.30, ShotQuality.BIG_CHANCE);
        }
        return ShotProfile.ofShot(0.30, kind, ShotQuality.HALF_CHANCE);
    }
}
