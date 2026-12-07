package org.tasktelemetry.matchsimulator.engine.team;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class PlayerTest {

    private static final PlayerAttributes ATTRIBUTES = new PlayerAttributes(50, 50, 50, 50, 50, 50, 50, 50, 50);

    @Test
    void theYoungestAndTheOldestAllowedAgesAreAccepted() {
        Player youngest = new Player("Luca Neri", Role.MIDFIELDER, Player.MIN_AGE, ATTRIBUTES);
        Player oldest = new Player("Marco Rossi", Role.MIDFIELDER, Player.MAX_AGE, ATTRIBUTES);

        assertThat(youngest.age()).isEqualTo(Player.MIN_AGE);
        assertThat(oldest.age()).isEqualTo(Player.MAX_AGE);
    }

    @Test
    void theDefaultAgeIsInsideTheAllowedRange() {
        assertThat(Player.DEFAULT_AGE).isBetween(Player.MIN_AGE, Player.MAX_AGE);
    }

    @Test
    void anAgeBelowTheMinimumIsRefusedWithTheRuleBoundsAndValue() {
        int tooYoung = Player.MIN_AGE - 1;

        assertAgeRefused(tooYoung);
    }

    @Test
    void anAgeAboveTheMaximumIsRefusedWithTheRuleBoundsAndValue() {
        int tooOld = Player.MAX_AGE + 1;

        assertAgeRefused(tooOld);
    }

    @Test
    void twoPlayersDifferingOnlyByAgeAreNotEqual() {
        Player young = new Player("Luca Neri", Role.MIDFIELDER, 18, ATTRIBUTES);
        Player prime = new Player("Luca Neri", Role.MIDFIELDER, 27, ATTRIBUTES);

        assertThat(young).isNotEqualTo(prime);
    }

    @Test
    void twoPlayersWithTheSameAgeAndTheSameDataAreEqual() {
        Player first = new Player("Luca Neri", Role.MIDFIELDER, 18, ATTRIBUTES);
        Player second = new Player("Luca Neri", Role.MIDFIELDER, 18, ATTRIBUTES);

        assertThat(first).isEqualTo(second).hasSameHashCodeAs(second);
    }

    private void assertAgeRefused(int age) {
        assertThatThrownBy(() -> new Player("Luca Neri", Role.MIDFIELDER, age, ATTRIBUTES))
                .isInstanceOf(IllegalArgumentException.class)
                .isInstanceOfSatisfying(TeamRuleViolation.class, violation -> {
                    assertThat(violation.rule()).isEqualTo(TeamRule.PLAYER_AGE_OUT_OF_RANGE);
                    assertThat(violation.arguments()).containsExactly(Player.MIN_AGE, Player.MAX_AGE, age);
                });
    }
}
