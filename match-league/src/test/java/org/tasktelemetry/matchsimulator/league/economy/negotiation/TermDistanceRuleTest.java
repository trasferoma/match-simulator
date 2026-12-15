package org.tasktelemetry.matchsimulator.league.economy.negotiation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.league.economy.DemandMotive;
import org.tasktelemetry.matchsimulator.league.economy.DemandReason;

class TermDistanceRuleTest {

    private final TermDistanceRule rule = TermDistanceRule.of(NegotiationProfile.defaults().term());

    @Test
    void thePreferredTermHasNoMotive() {
        assertThat(rule.motiveFor(1, 1)).isEmpty();
        assertThat(rule.motiveFor(2, 2)).isEmpty();
        assertThat(rule.motiveFor(3, 3)).isEmpty();
    }

    @Test
    void aTermOneYearAwayAsksEightPoints() {
        Optional<DemandMotive> longer = rule.motiveFor(1, 2);
        Optional<DemandMotive> shorter = rule.motiveFor(3, 2);

        assertThat(longer).contains(new DemandMotive(DemandReason.UNWANTED_TERM, 8));
        assertThat(shorter).contains(new DemandMotive(DemandReason.UNWANTED_TERM, 8));
    }

    @Test
    void aTermTwoYearsAwayAsksSixteenPoints() {
        Optional<DemandMotive> longer = rule.motiveFor(1, 3);
        Optional<DemandMotive> shorter = rule.motiveFor(3, 1);

        assertThat(longer).contains(new DemandMotive(DemandReason.UNWANTED_TERM, 16));
        assertThat(shorter).contains(new DemandMotive(DemandReason.UNWANTED_TERM, 16));
    }

    @Test
    void thePointsPerYearComeFromTheProfile() {
        TermDistanceProfile profile = new TermDistanceProfile(5, 80);
        TermDistanceRule fivePointsRule = TermDistanceRule.of(profile);

        Optional<DemandMotive> motive = fivePointsRule.motiveFor(1, 3);

        assertThat(motive).contains(new DemandMotive(DemandReason.UNWANTED_TERM, 10));
    }

    @Test
    void theSameInputGivesTheSameMotive() {
        Optional<DemandMotive> first = rule.motiveFor(2, 3);
        Optional<DemandMotive> second = rule.motiveFor(2, 3);

        assertThat(second).isEqualTo(first);
    }

    @Test
    void yearsOutsideOneToThreeAreRefused() {
        assertThatIllegalArgumentException().isThrownBy(() -> rule.motiveFor(0, 2));
        assertThatIllegalArgumentException().isThrownBy(() -> rule.motiveFor(4, 2));
        assertThatIllegalArgumentException().isThrownBy(() -> rule.motiveFor(2, 0));
        assertThatIllegalArgumentException().isThrownBy(() -> rule.motiveFor(2, 4));
    }

    @Test
    void aNullProfileIsRefused() {
        assertThatNullPointerException().isThrownBy(() -> TermDistanceRule.of(null));
    }
}
