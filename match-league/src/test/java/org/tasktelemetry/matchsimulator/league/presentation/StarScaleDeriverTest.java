package org.tasktelemetry.matchsimulator.league.presentation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.within;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.dugout.StarRater;
import org.tasktelemetry.matchsimulator.dugout.StarScale;
import org.tasktelemetry.matchsimulator.league.generation.AgeProfile;
import org.tasktelemetry.matchsimulator.league.generation.DivisionProfile;
import org.tasktelemetry.matchsimulator.league.generation.LeagueProfile;
import org.tasktelemetry.matchsimulator.league.generation.RoleProfiles;
import org.tasktelemetry.matchsimulator.league.generation.TalentProfile;
import org.tasktelemetry.matchsimulator.league.generation.TalentProfile.TalentRule;
import org.tasktelemetry.matchsimulator.league.generation.TierBand;
import org.tasktelemetry.matchsimulator.league.model.TeamTier;

class StarScaleDeriverTest {

    private static final int FIVE_STAR_MARGIN = 2;
    private static final int TEAMS_IN_THE_BAND = 20;
    private static final int ROUNDING_OF_THE_RATING = 1;

    private final StarScaleDeriver deriver = deriverWithMargin(FIVE_STAR_MARGIN);

    @Test
    void theFloorIsTheWeakestTypicalRatingAndTheThresholdTheStrongestOneMinusTheMargin() {
        LeagueProfile profile = LeagueProfile.defaults();

        StarScale scale = deriver.derive(profile);

        assertThat(scale).isEqualTo(new StarScale(31, 95));
    }

    @Test
    void withAnAgeProfileWithoutPenaltiesTheWindowIsTheOneWithoutAge() {
        AgeProfile noAgeEffect = new AgeProfile(17, 36, 26, 31, 0, 0);
        LeagueProfile profile = profileWith(55, 80, -10, noAgeEffect);

        StarScale scale = deriver.derive(profile);

        assertThat(scale).isEqualTo(new StarScale(52, 88));
    }

    @Test
    void theTalentsOfAWeakBandWidenTheWindowByTheirCompensationBelowAndTheirBonusAbove() {
        TalentProfile talents = TalentProfile.defaults();
        TalentRule weakTeamsRule = talents.ruleOf(TeamTier.WEAK);
        LeagueProfile withoutTalents = weakBandProfileWith(TalentProfile.none());
        LeagueProfile withTalents = weakBandProfileWith(talents);

        StarScale withoutTalentsScale = deriver.derive(withoutTalents);
        StarScale withTalentsScale = deriver.derive(withTalents);

        assertThat(withoutTalentsScale.floor() - withTalentsScale.floor())
                .isEqualTo(weakTeamsRule.maximumCompensation());
        assertThat(withTalentsScale.fiveStarThreshold() - withoutTalentsScale.fiveStarThreshold())
                .isCloseTo(weakTeamsRule.talentBonus(), within(ROUNDING_OF_THE_RATING));
    }

    @Test
    void theMarginMovesOnlyTheThreshold() {
        LeagueProfile profile = LeagueProfile.defaults();

        StarScale withoutMargin = deriverWithMargin(0).derive(profile);
        StarScale withMargin = deriverWithMargin(FIVE_STAR_MARGIN).derive(profile);

        assertThat(withMargin.floor()).isEqualTo(withoutMargin.floor());
        assertThat(withoutMargin.fiveStarThreshold() - withMargin.fiveStarThreshold()).isEqualTo(FIVE_STAR_MARGIN);
    }

    @Test
    void aHigherLowerSeriesRaisesTheFloorAndLeavesTheThreshold() {
        StarScale lower = deriver.derive(profileWith(55, 80, -10));
        StarScale higher = deriver.derive(profileWith(55, 80, -5));

        assertThat(higher.floor() - lower.floor()).isEqualTo(5);
        assertThat(higher.fiveStarThreshold()).isEqualTo(lower.fiveStarThreshold());
    }

    @Test
    void higherBandsMoveBothTheFloorAndTheThreshold() {
        StarScale lower = deriver.derive(profileWith(45, 65, -10));
        StarScale higher = deriver.derive(profileWith(50, 70, -10));

        assertThat(higher.floor() - lower.floor()).isEqualTo(5);
        assertThat(higher.fiveStarThreshold() - lower.fiveStarThreshold()).isEqualTo(5);
    }

    @Test
    void aMarginThatLeavesLessThanFourStepsBetweenFloorAndThresholdIsRefused() {
        StarScaleDeriver tooWide = deriverWithMargin(70);
        LeagueProfile profile = LeagueProfile.defaults();

        assertThatIllegalArgumentException()
                .isThrownBy(() -> tooWide.derive(profile))
                .withMessageContaining("five star threshold must be at least");
    }

    @Test
    void aNegativeMarginIsRefused() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new StarScaleSettings(-1))
                .withMessageContaining("-1");
    }

    @Test
    void theDefaultSettingsHaveANonNegativeMargin() {
        assertThat(StarScaleSettings.defaults().fiveStarMargin()).isNotNegative();
    }

    @Test
    void theDeriverNeedsItsCollaboratorsAndAProfile() {
        StarScaleSettings settings = StarScaleSettings.defaults();
        RoleProfiles roles = RoleProfiles.defaults();
        StarRater rater = new StarRater();

        assertThatNullPointerException().isThrownBy(() -> new StarScaleDeriver(null, roles, rater));
        assertThatNullPointerException().isThrownBy(() -> new StarScaleDeriver(settings, null, rater));
        assertThatNullPointerException().isThrownBy(() -> new StarScaleDeriver(settings, roles, null));
        assertThatNullPointerException().isThrownBy(() -> deriver.derive(null));
    }

    private static StarScaleDeriver deriverWithMargin(int fiveStarMargin) {
        StarScaleSettings settings = new StarScaleSettings(fiveStarMargin);
        RoleProfiles roles = RoleProfiles.defaults();
        StarRater rater = new StarRater();
        return new StarScaleDeriver(settings, roles, rater);
    }

    private static LeagueProfile weakBandProfileWith(TalentProfile talents) {
        TierBand band = new TierBand(TeamTier.WEAK, TEAMS_IN_THE_BAND, 55, 61);
        DivisionProfile first = new DivisionProfile("A", 1, List.of(band), 0);
        DivisionProfile second = DivisionProfile.lowerThan(first, "B", -10);
        AgeProfile ageProfile = AgeProfile.defaults();
        return new LeagueProfile(List.of(first, second), 3, 40, 70, ageProfile, talents);
    }

    private static LeagueProfile profileWith(int weakest, int strongest, int lowerSeriesShift) {
        AgeProfile ageProfile = AgeProfile.defaults();
        return profileWith(weakest, strongest, lowerSeriesShift, ageProfile);
    }

    private static LeagueProfile profileWith(
            int weakest, int strongest, int lowerSeriesShift, AgeProfile ageProfile) {
        TierBand band = new TierBand(TeamTier.MEDIUM, TEAMS_IN_THE_BAND, weakest, strongest);
        DivisionProfile first = new DivisionProfile("A", 1, List.of(band), 0);
        DivisionProfile second = DivisionProfile.lowerThan(first, "B", lowerSeriesShift);
        return new LeagueProfile(List.of(first, second), 3, 40, 70, ageProfile);
    }
}
