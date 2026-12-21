package org.tasktelemetry.matchsimulator.summary.analysis;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.event.EventType;
import org.tasktelemetry.matchsimulator.engine.pitch.ZoneRole;
import org.tasktelemetry.matchsimulator.engine.team.PlayStyle;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.engine.team.Team;

class MatchIndicatorsRecentTest {

    private static final double TOLERANCE = 1e-9;
    private static final int WINDOW_SECONDS = 300;
    private static final int DUEL_SECONDS = 10;

    private final MatchIndicatorsCalculator calculator = new MatchIndicatorsCalculator(AnalysisConfig.defaults());
    private final Team home = AnalysisTestEvents.team("H", PlayStyle.BALANCED);
    private final Team away = AnalysisTestEvents.team("A", PlayStyle.BALANCED);
    private final AnalysisTestEvents events = new AnalysisTestEvents();

    @Test
    void menAndQualityAreWeightedOnlyOnTheWindowWithTheLineupReachedBeforeIt() {
        Player defender = AnalysisTestEvents.starter(home, Role.DEFENDER, 0);
        Player midfielder = AnalysisTestEvents.starter(home, Role.MIDFIELDER, 0);
        Player benchForward = AnalysisTestEvents.benchPlayer(home, Role.FORWARD);
        events.elapse(600)
                .incident(EventType.RED_CARD, MatchSide.HOME, defender)
                .substitution(MatchSide.HOME, midfielder, benchForward, Role.FORWARD)
                .elapse(300)
                .elapse(WINDOW_SECONDS);

        SideIndicators indicators = calculateRecent(WINDOW_SECONDS).home();

        assertThat(indicators.averageMen().get(Role.DEFENDER)).isCloseTo(3.0, within(TOLERANCE));
        assertThat(indicators.averageMen().get(Role.MIDFIELDER)).isCloseTo(3.0, within(TOLERANCE));
        assertThat(indicators.averageMen().get(Role.FORWARD)).isCloseTo(3.0, within(TOLERANCE));
        assertThat(indicators.averageQuality().get(Role.FORWARD)).isCloseTo(60.0, within(TOLERANCE));
    }

    @ParameterizedTest
    @CsvSource({
            "291, false",
            "290, true",
            "289, true"
    })
    void aDuelCountsOnlyWhenItStartsInsideTheWindowAndTheBoundaryIsIncluded(int secondsAfterTheDuel,
            boolean counted) {
        events.elapse(1000)
                .duel(EventType.PASS_COMPLETED, MatchSide.HOME, ZoneRole.ATTACKING_THIRD, DUEL_SECONDS)
                .elapse(secondsAfterTheDuel);

        SideIndicators indicators = calculateRecent(WINDOW_SECONDS).home();

        double expectedShare = counted ? 1.0 : 0.5;
        assertThat(indicators.duelsWonShare().get(Role.FORWARD)).isEqualTo(expectedShare);
    }

    @Test
    void aWindowLongerThanTheMatchGivesTheValuesOfTheWholeMatchWithoutEffects() {
        Player defender = AnalysisTestEvents.starter(home, Role.DEFENDER, 0);
        events.elapse(600)
                .incident(EventType.RED_CARD, MatchSide.HOME, defender)
                .duel(EventType.PASS_COMPLETED, MatchSide.HOME, ZoneRole.ATTACKING_THIRD, DUEL_SECONDS)
                .possession(MatchSide.AWAY, ZoneRole.MIDFIELD, 40)
                .shot(MatchSide.AWAY, 0.30)
                .elapse(600);

        MatchIndicators recent = calculateRecent(100_000);
        MatchIndicators whole = calculator.calculate(events.list(), home, away);

        assertThat(recent.home()).usingRecursiveComparison().ignoringFields("effects").isEqualTo(whole.home());
        assertThat(recent.away()).usingRecursiveComparison().ignoringFields("effects").isEqualTo(whole.away());
        assertThat(recent.home().effects()).isEmpty();
        assertThat(recent.away().effects()).isEmpty();
    }

    @Test
    void theShootoutIsNotPartOfTheWindowClock() {
        events.duel(EventType.PASS_COMPLETED, MatchSide.HOME, ZoneRole.ATTACKING_THIRD, DUEL_SECONDS)
                .shootoutKick(MatchSide.AWAY);

        SideIndicators indicators = calculateRecent(DUEL_SECONDS).home();

        assertThat(indicators.duelsWonShare().get(Role.FORWARD)).isEqualTo(1.0);
    }

    @Test
    void aMatchWithoutEventsGivesNeutralValues() {
        SideIndicators indicators = calculateRecent(WINDOW_SECONDS).home();

        assertThat(indicators.duelsWonShare().get(Role.FORWARD)).isEqualTo(0.5);
        assertThat(indicators.possessionShare().get(Role.FORWARD)).isEqualTo(0.5);
        assertThat(indicators.averageMen().get(Role.FORWARD)).isZero();
        assertThat(indicators.expectedGoals()).isZero();
    }

    @Test
    void anAttackZoneWithoutEventsInTheWindowGivesNeutralShares() {
        events.duel(EventType.PASS_COMPLETED, MatchSide.HOME, ZoneRole.ATTACKING_THIRD, DUEL_SECONDS)
                .possession(MatchSide.AWAY, ZoneRole.MIDFIELD, 400);

        SideIndicators indicators = calculateRecent(WINDOW_SECONDS).home();

        assertThat(indicators.duelsWonShare().get(Role.FORWARD)).isEqualTo(0.5);
        assertThat(indicators.possessionShare().get(Role.FORWARD)).isEqualTo(0.5);
    }

    @Test
    void aWindowShorterThanOneSecondIsRejected() {
        events.elapse(600);

        assertThatThrownBy(() -> calculateRecent(0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("windowSeconds");
    }

    private MatchIndicators calculateRecent(int windowSeconds) {
        return calculator.calculateRecent(events.list(), home, away, windowSeconds);
    }
}
