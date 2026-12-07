package org.tasktelemetry.matchsimulator.league.generation;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.league.model.TeamTier;

class LeagueProfileTest {

    private static final int INDIVIDUAL_VARIATION = 3;
    private static final int COACH_READING_FROM = 40;
    private static final int COACH_READING_TO = 70;
    private static final int TEAMS_IN_THE_BAND = 20;
    private static final AgeProfile AGE_PROFILE = AgeProfile.defaults();

    @Test
    void theDefaultProfileHasTheWeakestTypicalStrengthInTheLowestSeriesAndTheStrongestInTheFirst() {
        LeagueProfile profile = LeagueProfile.defaults();

        assertThat(profile.weakestTypicalStrength()).isEqualTo(35);
        assertThat(profile.strongestTypicalStrength()).isEqualTo(80);
    }

    @Test
    void theTypicalStrengthsAreTheExtremesOfTheBandsMovedByTheLevelShiftOfTheirSeriesAndNothingElse() {
        LeagueProfile profile = profileWithOneBandAndLowerSeriesShiftedBy(-8);

        assertThat(profile.weakestTypicalStrength()).isEqualTo(60 - 8);
        assertThat(profile.strongestTypicalStrength()).isEqualTo(75);
    }

    @Test
    void aLowerSeriesShiftedUpwardsMakesTheFirstSeriesTheWeakestAndTheLowerOneTheStrongest() {
        LeagueProfile profile = profileWithOneBandAndLowerSeriesShiftedBy(4);

        assertThat(profile.weakestTypicalStrength()).isEqualTo(60);
        assertThat(profile.strongestTypicalStrength()).isEqualTo(75 + 4);
    }

    @Test
    void theBandsOfTheProfileMoveTheTypicalStrengths() {
        LeagueProfile lower = profileWithOneBand(50, 70, -10);
        LeagueProfile higher = profileWithOneBand(55, 75, -10);

        assertThat(higher.weakestTypicalStrength() - lower.weakestTypicalStrength()).isEqualTo(5);
        assertThat(higher.strongestTypicalStrength() - lower.strongestTypicalStrength()).isEqualTo(5);
    }

    private static LeagueProfile profileWithOneBandAndLowerSeriesShiftedBy(int levelShift) {
        return profileWithOneBand(60, 75, levelShift);
    }

    private static LeagueProfile profileWithOneBand(int weakest, int strongest, int levelShift) {
        TierBand band = new TierBand(TeamTier.MEDIUM, TEAMS_IN_THE_BAND, weakest, strongest);
        DivisionProfile first = new DivisionProfile("A", 1, List.of(band), 0);
        DivisionProfile second = DivisionProfile.lowerThan(first, "B", levelShift);
        List<DivisionProfile> divisions = List.of(first, second);
        return new LeagueProfile(divisions, INDIVIDUAL_VARIATION, COACH_READING_FROM, COACH_READING_TO, AGE_PROFILE);
    }
}
