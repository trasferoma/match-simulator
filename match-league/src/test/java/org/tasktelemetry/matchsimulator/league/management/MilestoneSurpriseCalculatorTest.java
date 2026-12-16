package org.tasktelemetry.matchsimulator.league.management;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.tasktelemetry.matchsimulator.league.management.ManagementSeasons.ALPHA;
import static org.tasktelemetry.matchsimulator.league.management.ManagementSeasons.DELTA;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.transition.MovementProfile;

class MilestoneSurpriseCalculatorTest {

    private static final double TOLERANCE = 1e-9;

    private final League league = ManagementSeasons.singleSeriesLeague(ALPHA);
    private final MilestoneSurpriseCalculator calculator = calculatorWith(new SurpriseProfile(0.5, 2.0));

    @ParameterizedTest
    @CsvSource({"Alpha, 0.5", "Bravo, 0.5", "Charlie, 1.0", "Delta, 2.0"})
    void promotionSurpriseGrowsTheFartherTheTeamWasExpectedFromThePromotionZone(String team, double factor) {
        assertThat(calculator.promotionFactorOf(league, team)).isCloseTo(factor, within(TOLERANCE));
    }

    @ParameterizedTest
    @CsvSource({"Alpha, 2.0", "Bravo, 1.0", "Charlie, 0.5", "Delta, 0.5"})
    void relegationSurpriseGrowsTheFartherTheTeamWasExpectedFromTheRelegationZone(String team, double factor) {
        assertThat(calculator.relegationFactorOf(league, team)).isCloseTo(factor, within(TOLERANCE));
    }

    @Test
    void cupSurpriseGoesFromTheMinimumWhenCertainToTheMaximumWhenImpossibleAndIsNeutralInTheMiddle() {
        assertThat(calculator.cupReachFactorOf(1.0)).isCloseTo(0.5, within(TOLERANCE));
        assertThat(calculator.cupReachFactorOf(0.5)).isCloseTo(1.0, within(TOLERANCE));
        assertThat(calculator.cupReachFactorOf(0.0)).isCloseTo(2.0, within(TOLERANCE));
    }

    @Test
    void cupSurpriseNeverDecreasesAsTheReachProbabilityFalls() {
        double likely = calculator.cupReachFactorOf(0.8);
        double even = calculator.cupReachFactorOf(0.4);
        double unlikely = calculator.cupReachFactorOf(0.1);

        assertThat(likely).isLessThan(even);
        assertThat(even).isLessThan(unlikely);
    }

    @Test
    void factorsThatAreBothOneTakeTheSurpriseOutOfEveryMilestone() {
        MilestoneSurpriseCalculator neutral = calculatorWith(new SurpriseProfile(1.0, 1.0));

        assertThat(neutral.promotionFactorOf(league, DELTA)).isEqualTo(1.0);
        assertThat(neutral.relegationFactorOf(league, ALPHA)).isEqualTo(1.0);
        assertThat(neutral.cupReachFactorOf(0.0)).isEqualTo(1.0);
    }

    private MilestoneSurpriseCalculator calculatorWith(SurpriseProfile surprise) {
        return new MilestoneSurpriseCalculator(ExpectedPositionRanker.standard(), MovementProfile.defaults(),
                surprise);
    }
}
