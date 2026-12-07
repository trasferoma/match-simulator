package org.tasktelemetry.matchsimulator.league.generation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.league.generation.TalentProfile.TalentRule;
import org.tasktelemetry.matchsimulator.league.model.TeamTier;

class LeagueProfileTest {

    private static final int INDIVIDUAL_VARIATION = 3;
    private static final int COACH_READING_FROM = 40;
    private static final int COACH_READING_TO = 70;
    private static final int TEAMS_IN_THE_BAND = 20;
    private static final AgeProfile NO_AGE_EFFECT = new AgeProfile(17, 36, 26, 31, 0, 0);
    private static final AgeProfile AGE_PROFILE = AgeProfile.defaults();
    private static final TalentRule TWO_TALENTS_AT_MOST = new TalentRule(1, 2, 15);

    @Test
    void theDefaultProfileHasTheWeakestTypicalStrengthInTheLowestSeriesAndTheStrongestInTheFirst() {
        LeagueProfile profile = LeagueProfile.defaults();
        int ageShift = profile.ageProfile().maximumShift();
        int weakTeamsCompensation = TWO_TALENTS_AT_MOST.maximumCompensation();

        assertThat(profile.weakestTypicalStrength()).isEqualTo(35 - ageShift - weakTeamsCompensation);
        assertThat(profile.strongestTypicalStrength()).isEqualTo(80 + ageShift);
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

    @Test
    void theMaximumAgeShiftWidensTheTypicalStrengthsOnBothSides() {
        LeagueProfile withoutAge = profile(TeamTier.MEDIUM, 60, 75, -8, NO_AGE_EFFECT, TalentProfile.none());
        LeagueProfile withAge = profile(TeamTier.MEDIUM, 60, 75, -8, AGE_PROFILE, TalentProfile.none());

        int ageShift = AGE_PROFILE.maximumShift();
        assertThat(withoutAge.weakestTypicalStrength() - withAge.weakestTypicalStrength()).isEqualTo(ageShift);
        assertThat(withAge.strongestTypicalStrength() - withoutAge.strongestTypicalStrength()).isEqualTo(ageShift);
    }

    @Test
    void theTalentsOfABandRaiseItsStrongestAndLowerItsWeakestByTheBonusAndTheCompensation() {
        TalentProfile weakTalents = new TalentProfile(
                Map.of(TeamTier.WEAK, TWO_TALENTS_AT_MOST), TalentProfile.none().ageWeights());
        LeagueProfile withoutTalents = profile(TeamTier.WEAK, 50, 60, -8, NO_AGE_EFFECT, TalentProfile.none());
        LeagueProfile withTalents = profile(TeamTier.WEAK, 50, 60, -8, NO_AGE_EFFECT, weakTalents);

        int weakestMovedBy = withoutTalents.weakestTypicalStrength() - withTalents.weakestTypicalStrength();
        int strongestMovedBy = withTalents.strongestTypicalStrength() - withoutTalents.strongestTypicalStrength();
        assertThat(weakestMovedBy).isEqualTo(TWO_TALENTS_AT_MOST.maximumCompensation());
        assertThat(strongestMovedBy).isEqualTo(TWO_TALENTS_AT_MOST.talentBonus());
    }

    @Test
    void theTalentsOfAnotherTierDoNotMoveTheTypicalStrengthsOfABand() {
        TalentProfile strongTalents = new TalentProfile(
                Map.of(TeamTier.STRONG, TWO_TALENTS_AT_MOST), TalentProfile.none().ageWeights());
        LeagueProfile withoutTalents = profile(TeamTier.WEAK, 50, 60, -8, NO_AGE_EFFECT, TalentProfile.none());
        LeagueProfile withTalents = profile(TeamTier.WEAK, 50, 60, -8, NO_AGE_EFFECT, strongTalents);

        assertThat(withTalents.weakestTypicalStrength()).isEqualTo(withoutTalents.weakestTypicalStrength());
        assertThat(withTalents.strongestTypicalStrength()).isEqualTo(withoutTalents.strongestTypicalStrength());
    }

    @Test
    void aBandWhoseTalentWouldLeaveTheScaleIsRefusedNamingSeriesBandAndValue() {
        TalentProfile weakTalents = new TalentProfile(
                Map.of(TeamTier.WEAK, TWO_TALENTS_AT_MOST), TalentProfile.none().ageWeights());

        assertThat(profile(TeamTier.WEAK, 55, 65, -8, NO_AGE_EFFECT, weakTalents)).isNotNull();
        assertThatIllegalArgumentException()
                .isThrownBy(() -> profile(TeamTier.WEAK, 55, 66, -8, NO_AGE_EFFECT, weakTalents))
                .withMessageContaining("division A, band WEAK, strength 66")
                .withMessageContaining("was 101");
    }

    @Test
    void aBandWhoseCompensationWouldLeaveTheScaleIsRefusedWhileTheSameBandWithoutTalentsIsAccepted() {
        TalentProfile weakTalents = new TalentProfile(
                Map.of(TeamTier.WEAK, TWO_TALENTS_AT_MOST), TalentProfile.none().ageWeights());

        assertThat(profile(TeamTier.WEAK, 29, 40, 4, NO_AGE_EFFECT, TalentProfile.none())).isNotNull();
        assertThatIllegalArgumentException()
                .isThrownBy(() -> profile(TeamTier.WEAK, 29, 40, 4, NO_AGE_EFFECT, weakTalents))
                .withMessageContaining("band WEAK")
                .withMessageContaining("was 0");
    }

    @Test
    void theConstructorWithoutTalentsGivesAProfileWithoutTalentRules() {
        TierBand band = new TierBand(TeamTier.WEAK, TEAMS_IN_THE_BAND, 50, 60);
        DivisionProfile first = new DivisionProfile("A", 1, List.of(band), 0);

        LeagueProfile profile = new LeagueProfile(
                List.of(first), INDIVIDUAL_VARIATION, COACH_READING_FROM, COACH_READING_TO, NO_AGE_EFFECT);

        assertThat(profile.talents()).isEqualTo(TalentProfile.none());
    }

    private static LeagueProfile profileWithOneBandAndLowerSeriesShiftedBy(int levelShift) {
        return profileWithOneBand(60, 75, levelShift);
    }

    private static LeagueProfile profileWithOneBand(int weakest, int strongest, int levelShift) {
        return profile(TeamTier.MEDIUM, weakest, strongest, levelShift, NO_AGE_EFFECT, TalentProfile.none());
    }

    private static LeagueProfile profile(
            TeamTier tier, int weakest, int strongest, int levelShift, AgeProfile ageProfile, TalentProfile talents) {
        TierBand band = new TierBand(tier, TEAMS_IN_THE_BAND, weakest, strongest);
        DivisionProfile first = new DivisionProfile("A", 1, List.of(band), 0);
        DivisionProfile second = DivisionProfile.lowerThan(first, "B", levelShift);
        List<DivisionProfile> divisions = List.of(first, second);
        return new LeagueProfile(
                divisions, INDIVIDUAL_VARIATION, COACH_READING_FROM, COACH_READING_TO, ageProfile, talents);
    }
}
