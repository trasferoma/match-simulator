package org.tasktelemetry.matchsimulator.league.economy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.dugout.StarScale;
import org.tasktelemetry.matchsimulator.engine.team.DevelopmentTraits;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.PlayerAttributes;
import org.tasktelemetry.matchsimulator.engine.team.Role;

class PreferredTermRuleTest {

    private static final StarScale SCALE = new StarScale(20, 80);
    private static final int WEAK_LEVEL = 20;
    private static final int STRONG_LEVEL = 80;
    private static final int LEVEL_AT_STRONG_THRESHOLD = 62;
    private static final int LEVEL_JUST_BELOW_STRONG_THRESHOLD = 61;

    private final EconomyProfile economy = EconomyProfile.defaults();
    private final PlayerValuer valuer = PlayerValuer.of(economy.value(), SCALE);
    private final PreferredTermRule rule = PreferredTermRule.of(economy.term(), valuer);

    @Test
    void theYoungestPlayersPreferOneYearUpToTheLastAgeOfTheProfile() {
        int lastAge = economy.term().youngestAgeForOneYear();

        assertThat(rule.yearsFor(playerOf(WEAK_LEVEL, Player.MIN_AGE))).isEqualTo(1);
        assertThat(rule.yearsFor(playerOf(WEAK_LEVEL, lastAge))).isEqualTo(1);
    }

    @Test
    void thePlayersBetweenYoungAndMaturePreferTwoYears() {
        int firstAge = economy.term().youngestAgeForOneYear() + 1;
        int lastAge = economy.term().matureAge() - 1;

        assertThat(rule.yearsFor(playerOf(WEAK_LEVEL, firstAge))).isEqualTo(2);
        assertThat(rule.yearsFor(playerOf(WEAK_LEVEL, lastAge))).isEqualTo(2);
    }

    @Test
    void theMaturePlayersPreferThreeYears() {
        int matureAge = economy.term().matureAge();

        assertThat(rule.yearsFor(playerOf(WEAK_LEVEL, matureAge))).isEqualTo(3);
        assertThat(rule.yearsFor(playerOf(WEAK_LEVEL, Player.MAX_AGE))).isEqualTo(3);
    }

    @Test
    void aStrongPlayerBeforeMaturityAsksOneYearLess() {
        int middleAge = economy.term().youngestAgeForOneYear() + 3;
        int lastAgeBeforeMaturity = economy.term().matureAge() - 1;

        assertThat(rule.yearsFor(playerOf(STRONG_LEVEL, middleAge))).isEqualTo(1);
        assertThat(rule.yearsFor(playerOf(STRONG_LEVEL, lastAgeBeforeMaturity))).isEqualTo(1);
    }

    @Test
    void aStrongPlayerNeverGoesBelowOneYear() {
        int youngestAge = Player.MIN_AGE;

        assertThat(rule.yearsFor(playerOf(STRONG_LEVEL, youngestAge))).isEqualTo(1);
    }

    @Test
    void aStrongMaturePlayerKeepsThreeYears() {
        int matureAge = economy.term().matureAge();

        assertThat(rule.yearsFor(playerOf(STRONG_LEVEL, matureAge))).isEqualTo(3);
    }

    @Test
    void theStrongLevelStartsExactlyAtTheFractionOfTheProfile() {
        int middleAge = economy.term().youngestAgeForOneYear() + 3;

        assertThat(rule.yearsFor(playerOf(LEVEL_AT_STRONG_THRESHOLD, middleAge))).isEqualTo(1);
        assertThat(rule.yearsFor(playerOf(LEVEL_JUST_BELOW_STRONG_THRESHOLD, middleAge))).isEqualTo(2);
    }

    @Test
    void theYearsAreAlwaysFromOneToThree() {
        for (int age = Player.MIN_AGE; age <= Player.MAX_AGE; age++) {
            int weakYears = rule.yearsFor(playerOf(WEAK_LEVEL, age));
            int strongYears = rule.yearsFor(playerOf(STRONG_LEVEL, age));

            assertThat(weakYears).isBetween(1, 3);
            assertThat(strongYears).isBetween(1, 3);
        }
    }

    @Test
    void theNullInputsAreRefused() {
        assertThatNullPointerException().isThrownBy(() -> PreferredTermRule.of(null, valuer));
        assertThatNullPointerException().isThrownBy(() -> PreferredTermRule.of(economy.term(), null));
        assertThatNullPointerException().isThrownBy(() -> rule.yearsFor(null));
    }

    private Player playerOf(int level, int age) {
        PlayerAttributes attributes = new PlayerAttributes(level, level, level, level, level, level, level, level,
                level);
        return new Player("Rossi", Role.MIDFIELDER, age, attributes, DevelopmentTraits.NEUTRAL);
    }
}
