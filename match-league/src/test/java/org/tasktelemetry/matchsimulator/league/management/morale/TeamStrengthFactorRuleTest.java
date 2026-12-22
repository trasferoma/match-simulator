package org.tasktelemetry.matchsimulator.league.management.morale;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.tasktelemetry.matchsimulator.league.management.ManagementSeasons.ALPHA;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.tasktelemetry.matchsimulator.league.management.ManagementSeasons;
import org.tasktelemetry.matchsimulator.league.model.Season;

class TeamStrengthFactorRuleTest {

    private final TeamStrengthFactorRule rule = TeamStrengthFactorRule.standard();

    @ParameterizedTest
    @CsvSource({"1000,1.030", "934,1.030", "0,0.970", "66,0.970", "500,1.000"})
    void theFactorIsTheOneOfTheBandOfTheMoraleOfTheTeam(int moraleTenths, double expectedFactor) {
        Season season = seasonWithMoraleOfAlpha(moraleTenths);

        double factor = rule.factorOf(season, ALPHA);

        assertThat(factor).isEqualTo(expectedFactor);
    }

    @Test
    void withoutMoraleTheFactorIsNeutralWhateverTheMorale() {
        Season season = seasonWithMoraleOfAlpha(1000);

        double factor = TeamStrengthFactorRule.withoutMorale().factorOf(season, ALPHA);

        assertThat(factor).isEqualTo(1.0);
    }

    @Test
    void aTeamOutsideTheLeagueIsRejected() {
        Season season = seasonWithMoraleOfAlpha(500);

        assertThatIllegalArgumentException().isThrownBy(() -> rule.factorOf(season, "Nobody"));
    }

    private Season seasonWithMoraleOfAlpha(int moraleTenths) {
        Season season = new Season(ManagementSeasons.singleSeriesLeagueWithoutUser());
        LeagueMorale morale = LeagueMorale.neutral().with(ALPHA, new TeamMorale(moraleTenths, 0, 0));
        season.recordMorale(morale);
        return season;
    }
}
