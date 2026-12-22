package org.tasktelemetry.matchsimulator.league.management.morale;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.within;
import static org.tasktelemetry.matchsimulator.league.management.ManagementSeasons.ALPHA;
import static org.tasktelemetry.matchsimulator.league.management.ManagementSeasons.BRAVO;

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

    @ParameterizedTest
    @CsvSource({
        "REST,1000,1.0094", "REST,0,0.9506", "REST,500,0.98",
        "EXTRA_TRAINING,1000,1.0506", "EXTRA_TRAINING,0,0.9894", "EXTRA_TRAINING,500,1.02"})
    void theFactorOfTheUserWithAPendingChoiceIsTheBandTimesTheFactorOfTheChoice(TrainingChoice choice,
            int moraleTenths, double expectedFactor) {
        Season season = seasonOfUserAlphaWithMoraleAndPendingChoice(moraleTenths, choice);

        double factor = rule.factorOf(season, ALPHA);

        assertThat(factor).isCloseTo(expectedFactor, within(1e-9));
    }

    @Test
    void theFactorOfAnotherTeamAndOfTheUserWithoutAPendingChoiceIsOnlyTheBand() {
        Season withChoice = seasonOfUserAlphaWithMoraleAndPendingChoice(1000, TrainingChoice.REST);
        Season withoutChoice = seasonOfUserAlpha(1000);

        double otherTeamFactor = rule.factorOf(withChoice, BRAVO);
        double userWithoutChoiceFactor = rule.factorOf(withoutChoice, ALPHA);

        assertThat(otherTeamFactor).isEqualTo(1.0);
        assertThat(userWithoutChoiceFactor).isEqualTo(1.030);
    }

    @Test
    void withoutMoraleThePendingChoiceDoesNotChangeTheNeutralFactor() {
        Season season = seasonOfUserAlphaWithMoraleAndPendingChoice(1000, TrainingChoice.EXTRA_TRAINING);

        double factor = TeamStrengthFactorRule.withoutMorale().factorOf(season, ALPHA);

        assertThat(factor).isEqualTo(1.0);
    }

    @Test
    void aTeamOutsideTheLeagueIsRejected() {
        Season season = seasonWithMoraleOfAlpha(500);

        assertThatIllegalArgumentException().isThrownBy(() -> rule.factorOf(season, "Nobody"));
    }

    private Season seasonOfUserAlphaWithMoraleAndPendingChoice(int moraleTenths, TrainingChoice choice) {
        Season season = seasonOfUserAlpha(moraleTenths);
        TrainingStatus pending = TrainingStatus.free().choosing(choice, TrainingProfile.defaults());
        season.recordTraining(pending);
        return season;
    }

    private Season seasonOfUserAlpha(int moraleTenths) {
        Season season = new Season(ManagementSeasons.singleSeriesLeague(ALPHA));
        LeagueMorale morale = LeagueMorale.neutral().with(ALPHA, new TeamMorale(moraleTenths, 0, 0));
        season.recordMorale(morale);
        return season;
    }

    private Season seasonWithMoraleOfAlpha(int moraleTenths) {
        Season season = new Season(ManagementSeasons.singleSeriesLeagueWithoutUser());
        LeagueMorale morale = LeagueMorale.neutral().with(ALPHA, new TeamMorale(moraleTenths, 0, 0));
        season.recordMorale(morale);
        return season;
    }
}
