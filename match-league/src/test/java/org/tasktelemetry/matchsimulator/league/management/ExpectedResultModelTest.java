package org.tasktelemetry.matchsimulator.league.management;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.within;

import org.junit.jupiter.api.Test;

class ExpectedResultModelTest {

    private static final double TOLERANCE = 0.0005;

    private final ExpectedResultModel model = ExpectedResultModel.standard();

    @Test
    void withEqualStrengthsTheHomeTeamExpectsMoreThanHalfAndTheAwayTeamLess() {
        assertThat(model.expectedScore(60, 60, true)).isGreaterThan(0.5);
        assertThat(model.expectedScore(60, 60, false)).isLessThan(0.5);
    }

    @Test
    void theTwoScoresWithTheFieldsSwappedSumToOne() {
        double atHome = model.expectedScore(64, 58, true);
        double sameMatchFromTheOpponent = model.expectedScore(58, 64, false);

        assertThat(atHome + sameMatchFromTheOpponent).isCloseTo(1.0, within(1e-12));
    }

    @Test
    void theValuesOfTheSpecificationExample() {
        assertThat(model.expectedScore(64, 58, true)).isCloseTo(0.658, within(TOLERANCE));
        assertThat(model.expectedScore(64, 58, false)).isCloseTo(0.533, within(TOLERANCE));
        assertThat(model.expectedScore(52, 70, false)).isCloseTo(0.190, within(TOLERANCE));
    }

    @Test
    void theExpectedScoreGrowsWithTheStrengthOfTheTeam() {
        double weaker = model.expectedScore(55, 60, true);
        double stronger = model.expectedScore(65, 60, true);

        assertThat(stronger).isGreaterThan(weaker);
    }

    @Test
    void theExponentOfTheProfileChangesTheResult() {
        MatchImpactProfile defaults = ManagementProfile.defaults().matchImpact();
        MatchImpactProfile gentler = new MatchImpactProfile(defaults.leagueWeightTenths(),
                defaults.cupWeightTenths(), 1.0, defaults.homeFactor());
        ExpectedResultModel gentlerModel = new ExpectedResultModel(gentler);

        assertThat(gentlerModel.expectedScore(64, 58, true)).isLessThan(model.expectedScore(64, 58, true));
    }

    @Test
    void theHomeFactorOfTheProfileChangesTheResult() {
        MatchImpactProfile defaults = ManagementProfile.defaults().matchImpact();
        MatchImpactProfile noAdvantage = new MatchImpactProfile(defaults.leagueWeightTenths(),
                defaults.cupWeightTenths(), defaults.strengthExponent(), 1.0);
        ExpectedResultModel neutralModel = new ExpectedResultModel(noAdvantage);

        assertThat(neutralModel.expectedScore(60, 60, true)).isCloseTo(0.5, within(1e-12));
        assertThat(neutralModel.expectedScore(60, 60, false)).isCloseTo(0.5, within(1e-12));
    }

    @Test
    void nonPositiveOrNonFiniteStrengthsAreRejected() {
        assertThatIllegalArgumentException().isThrownBy(() -> model.expectedScore(0, 60, true));
        assertThatIllegalArgumentException().isThrownBy(() -> model.expectedScore(60, -1, true));
        assertThatIllegalArgumentException().isThrownBy(() -> model.expectedScore(Double.NaN, 60, true));
        assertThatIllegalArgumentException()
                .isThrownBy(() -> model.expectedScore(60, Double.POSITIVE_INFINITY, false));
    }

    @Test
    void theScoreIsAlwaysBetweenZeroAndOneExcluded() {
        assertThat(model.expectedScore(100, 1, true)).isStrictlyBetween(0.0, 1.0);
        assertThat(model.expectedScore(1, 100, false)).isStrictlyBetween(0.0, 1.0);
    }
}
