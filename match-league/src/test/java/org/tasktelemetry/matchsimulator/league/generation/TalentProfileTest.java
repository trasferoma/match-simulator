package org.tasktelemetry.matchsimulator.league.generation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.offset;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.league.generation.TalentProfile.AgeWeight;
import org.tasktelemetry.matchsimulator.league.generation.TalentProfile.TalentRule;
import org.tasktelemetry.matchsimulator.league.model.TeamTier;

class TalentProfileTest {

    private static final double WEIGHT_PRECISION = 0.0001;

    @Test
    void theDefaultProfileGivesOneOrTwoTalentsOfFifteenPointsToTheWeakTeamsOnly() {
        TalentProfile profile = TalentProfile.defaults();

        assertThat(profile.ruleOf(TeamTier.WEAK)).isEqualTo(new TalentRule(1, 2, 15));
        assertThat(profile.ruleOf(TeamTier.MEDIUM).hasTalents()).isFalse();
        assertThat(profile.ruleOf(TeamTier.STRONG).hasTalents()).isFalse();
    }

    @Test
    void theDefaultWeightsFallWithTheAgeInFourSteps() {
        TalentProfile profile = TalentProfile.defaults();

        assertThat(profile.weightOf(17)).isEqualTo(3.0, offset(WEIGHT_PRECISION));
        assertThat(profile.weightOf(21)).isEqualTo(3.0, offset(WEIGHT_PRECISION));
        assertThat(profile.weightOf(22)).isEqualTo(2.0, offset(WEIGHT_PRECISION));
        assertThat(profile.weightOf(26)).isEqualTo(2.0, offset(WEIGHT_PRECISION));
        assertThat(profile.weightOf(27)).isEqualTo(1.0, offset(WEIGHT_PRECISION));
        assertThat(profile.weightOf(30)).isEqualTo(1.0, offset(WEIGHT_PRECISION));
        assertThat(profile.weightOf(31)).isEqualTo(0.5, offset(WEIGHT_PRECISION));
        assertThat(profile.weightOf(36)).isEqualTo(0.5, offset(WEIGHT_PRECISION));
    }

    @Test
    void theProfileWithoutTalentsHasNoRuleForAnyTier() {
        TalentProfile profile = TalentProfile.none();

        for (TeamTier tier : TeamTier.values()) {
            assertThat(profile.ruleOf(tier).hasTalents()).isFalse();
        }
    }

    @Test
    void theMaximumCompensationIsTheDropOfTheOthersWhenTheMostTalentsAreDrawnRoundedUp() {
        assertThat(new TalentRule(1, 2, 15).maximumCompensation()).isEqualTo(2);
        assertThat(new TalentRule(1, 1, 15).maximumCompensation()).isEqualTo(1);
        assertThat(TalentRule.none().maximumCompensation()).isZero();
    }

    @Test
    void aRuleNeedsOrderedCountsRoomForCompensationAndAPositiveBonus() {
        assertThatIllegalArgumentException().isThrownBy(() -> new TalentRule(-1, 2, 15))
                .withMessageContaining("-1");
        assertThatIllegalArgumentException().isThrownBy(() -> new TalentRule(3, 2, 15))
                .withMessageContaining("minimum talents 3");
        assertThatIllegalArgumentException().isThrownBy(() -> new TalentRule(1, SquadGenerator.ROSTER_SIZE, 15))
                .withMessageContaining("compensate");
        assertThatIllegalArgumentException().isThrownBy(() -> new TalentRule(1, 2, 0))
                .withMessageContaining("bonus");
        assertThatIllegalArgumentException().isThrownBy(() -> new TalentRule(0, 0, 5))
                .withMessageContaining("bonus");
    }

    @Test
    void theWeightsMustStartFromTheYoungestAgeAndAscendStrictly() {
        Map<TeamTier, TalentRule> rules = Map.of();

        assertThatIllegalArgumentException()
                .isThrownBy(() -> new TalentProfile(rules, List.of()))
                .withMessageContaining("start from");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new TalentProfile(rules, List.of(new AgeWeight(20, 1.0))))
                .withMessageContaining("start from");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new TalentProfile(rules, List.of(new AgeWeight(Player.MIN_AGE, 1.0), new AgeWeight(Player.MIN_AGE, 2.0))))
                .withMessageContaining("ascending");
    }

    @Test
    void aWeightMustBePositive() {
        assertThatIllegalArgumentException().isThrownBy(() -> new AgeWeight(Player.MIN_AGE, 0.0))
                .withMessageContaining("positive");
        assertThatIllegalArgumentException().isThrownBy(() -> new AgeWeight(Player.MIN_AGE, Double.NaN))
                .withMessageContaining("positive");
    }

    @Test
    void theProfileNeedsItsParts() {
        assertThatNullPointerException().isThrownBy(() -> new TalentProfile(null, List.of()));
        assertThatNullPointerException().isThrownBy(() -> new TalentProfile(Map.of(), null));
    }
}
