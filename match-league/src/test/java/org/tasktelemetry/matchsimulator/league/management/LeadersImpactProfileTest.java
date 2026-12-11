package org.tasktelemetry.matchsimulator.league.management;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

class LeadersImpactProfileTest {

    private static final List<Integer> VALID = List.of(20, 10, 5);

    @Test
    void theBonusOfAPositionIsTheOneAtThatPositionCountingFromTheFirst() {
        LeadersImpactProfile profile = new LeadersImpactProfile(List.of(30, 20), List.of(40, 15, 10));

        assertThat(profile.scorerBonusTenthsOf(1)).hasValue(30);
        assertThat(profile.scorerBonusTenthsOf(2)).hasValue(20);
        assertThat(profile.goalkeeperBonusTenthsOf(1)).hasValue(40);
        assertThat(profile.goalkeeperBonusTenthsOf(3)).hasValue(10);
    }

    @Test
    void aPositionBeyondTheListOrBelowTheFirstHasNoBonus() {
        LeadersImpactProfile profile = new LeadersImpactProfile(List.of(30, 20), List.of(40));

        assertThat(profile.scorerBonusTenthsOf(3)).isEmpty();
        assertThat(profile.goalkeeperBonusTenthsOf(2)).isEmpty();
        assertThat(profile.scorerBonusTenthsOf(0)).isEmpty();
        assertThat(profile.goalkeeperBonusTenthsOf(-1)).isEmpty();
    }

    @Test
    void equalBonusesAcrossPositionsAreAccepted() {
        LeadersImpactProfile profile = new LeadersImpactProfile(List.of(10, 10, 10), VALID);

        assertThat(profile.scorerBonusTenths()).containsExactly(10, 10, 10);
    }

    @Test
    void aBonusThatIsNotPositiveIsRejected() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new LeadersImpactProfile(List.of(20, 0), VALID))
                .withMessageContaining("scorer bonus must be positive");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new LeadersImpactProfile(VALID, List.of(-5)))
                .withMessageContaining("goalkeeper bonus must be positive");
    }

    @Test
    void bonusesThatGrowWithThePositionAreRejected() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new LeadersImpactProfile(List.of(10, 20), VALID))
                .withMessageContaining("scorer bonuses must not grow");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new LeadersImpactProfile(VALID, List.of(20, 10, 15)))
                .withMessageContaining("goalkeeper bonuses must not grow");
    }

    @Test
    void anEmptyListIsRejected() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new LeadersImpactProfile(List.of(), VALID))
                .withMessageContaining("scorer bonuses must not be empty");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new LeadersImpactProfile(VALID, List.of()))
                .withMessageContaining("goalkeeper bonuses must not be empty");
    }

    @Test
    void aNullListIsRejected() {
        assertThatNullPointerException().isThrownBy(() -> new LeadersImpactProfile(null, VALID));
        assertThatNullPointerException().isThrownBy(() -> new LeadersImpactProfile(VALID, null));
    }

    @Test
    void theListsAreCopied() {
        List<Integer> scorers = new ArrayList<>(VALID);
        LeadersImpactProfile profile = new LeadersImpactProfile(scorers, VALID);

        scorers.set(0, 99);

        assertThat(profile.scorerBonusTenths()).containsExactly(20, 10, 5);
    }
}
