package org.tasktelemetry.matchsimulator.engine.team;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class DevelopmentTraitsTest {

    private static final PlayerAttributes ATTRIBUTES = new PlayerAttributes(50, 50, 50, 50, 50, 50, 50, 50, 50);

    @Test
    void theNeutralTraitsAreFiftyAndFifty() {
        assertThat(DevelopmentTraits.NEUTRAL).isEqualTo(new DevelopmentTraits(50, 50));
    }

    @Test
    void theLowestAndTheHighestAllowedValuesAreAccepted() {
        DevelopmentTraits lowest = new DevelopmentTraits(DevelopmentTraits.MIN_VALUE, DevelopmentTraits.MIN_VALUE);
        DevelopmentTraits highest = new DevelopmentTraits(DevelopmentTraits.MAX_VALUE, DevelopmentTraits.MAX_VALUE);

        assertThat(lowest.growth()).isEqualTo(1);
        assertThat(highest.resilience()).isEqualTo(100);
    }

    @Test
    void aGrowthOutOfScaleIsRefusedWithTheTraitTheBoundsAndTheValue() {
        assertThatThrownBy(() -> new DevelopmentTraits(0, 50)).isInstanceOfSatisfying(TeamRuleViolation.class,
                violation -> {
                    assertThat(violation.rule()).isEqualTo(TeamRule.TRAIT_OUT_OF_SCALE);
                    assertThat(violation.arguments()).containsExactly("growth", 1, 100, 0);
                });
    }

    @Test
    void aResilienceOutOfScaleIsRefusedWithTheTraitTheBoundsAndTheValue() {
        assertThatThrownBy(() -> new DevelopmentTraits(50, 101)).isInstanceOfSatisfying(TeamRuleViolation.class,
                violation -> {
                    assertThat(violation.rule()).isEqualTo(TeamRule.TRAIT_OUT_OF_SCALE);
                    assertThat(violation.arguments()).containsExactly("resilience", 1, 100, 101);
                });
    }

    @Test
    void aPlayerBuiltWithoutTraitsHasTheNeutralOnes() {
        Player player = new Player("Luca Neri", Role.MIDFIELDER, 20, ATTRIBUTES);

        assertThat(player.traits()).isEqualTo(DevelopmentTraits.NEUTRAL);
    }

    @Test
    void aPlayerWithoutTraitsEqualsAPlayerWithTheExplicitNeutralTraits() {
        Player implicit = new Player("Luca Neri", Role.MIDFIELDER, 20, ATTRIBUTES);
        Player explicit = new Player("Luca Neri", Role.MIDFIELDER, 20, ATTRIBUTES, DevelopmentTraits.NEUTRAL);

        assertThat(implicit).isEqualTo(explicit).hasSameHashCodeAs(explicit);
    }

    @Test
    void withTraitsKeepsEveryOtherDataAndReplacesTheTraits() {
        Player original = new Player("Luca Neri", Role.MIDFIELDER, 20, ATTRIBUTES);
        DevelopmentTraits gifted = new DevelopmentTraits(80, 30);

        Player changed = original.withTraits(gifted);

        assertThat(changed.traits()).isEqualTo(gifted);
        assertThat(changed.name()).isEqualTo(original.name());
        assertThat(changed.role()).isEqualTo(original.role());
        assertThat(changed.age()).isEqualTo(original.age());
        assertThat(changed.attributes()).isEqualTo(original.attributes());
        assertThat(original.traits()).isEqualTo(DevelopmentTraits.NEUTRAL);
    }

    @Test
    void twoPlayersDifferingOnlyByTraitsAreNotEqual() {
        Player first = new Player("Luca Neri", Role.MIDFIELDER, 20, ATTRIBUTES, new DevelopmentTraits(80, 50));
        Player second = new Player("Luca Neri", Role.MIDFIELDER, 20, ATTRIBUTES, new DevelopmentTraits(20, 50));

        assertThat(first).isNotEqualTo(second);
    }

    @Test
    void thePlayerTextShowsTheTraits() {
        Player player = new Player("Luca Neri", Role.MIDFIELDER, 20, ATTRIBUTES, new DevelopmentTraits(80, 30));

        assertThat(player.toString()).endsWith("traits=DevelopmentTraits[growth=80, resilience=30]]");
    }

    @Test
    void aPlayerWithoutTraitsIsRefused() {
        assertThatThrownBy(() -> new Player("Luca Neri", Role.MIDFIELDER, 20, ATTRIBUTES, null))
                .isInstanceOf(NullPointerException.class);
    }
}
