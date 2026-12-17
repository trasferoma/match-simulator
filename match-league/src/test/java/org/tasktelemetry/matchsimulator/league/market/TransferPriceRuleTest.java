package org.tasktelemetry.matchsimulator.league.market;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.dugout.StarScale;
import org.tasktelemetry.matchsimulator.engine.team.DevelopmentTraits;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.PlayerAttributes;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.league.economy.EconomyProfile;
import org.tasktelemetry.matchsimulator.league.economy.PlayerValuer;
import org.tasktelemetry.matchsimulator.league.economy.ValueProfile;

class TransferPriceRuleTest {

    private static final StarScale SCALE = new StarScale(20, 80);
    private static final int LEVEL_ZERO = 20;
    private static final int LEVEL_ONE = 80;
    private static final int NEUTRAL_GROWTH = 50;
    private static final int PRIME_AGE = 26;
    private static final int LOWEST_USER_PERCENT = 30;
    private static final int HIGHEST_PERCENT = 100;

    private final PriceProfile profile = withMultiplier(1.0);

    @Test
    void aPlayerOfValue1200ListedAtSixtyPercentCostsTheSpecExampleAndIsABargain() {
        TransferPriceRule rule = ruleForPlayersWorth(1200);
        Player player = primePlayer();

        int price = rule.priceOf(player, 60);

        assertThat(price).isEqualTo(720);
        assertThat(rule.isBargain(player, price)).isTrue();
    }

    @Test
    void theSamePlayerAtSeventyPercentCostsMoreAndIsNotABargain() {
        TransferPriceRule rule = ruleForPlayersWorth(1200);
        Player player = primePlayer();

        int price = rule.priceOf(player, 70);

        assertThat(price).isEqualTo(840);
        assertThat(rule.isBargain(player, price)).isFalse();
    }

    @Test
    void aPriceJustBelowTheBargainLimitIsABargain() {
        TransferPriceRule rule = ruleForPlayersWorth(1200);

        assertThat(rule.isBargain(primePlayer(), 839)).isTrue();
        assertThat(rule.isBargain(primePlayer(), 840)).isFalse();
    }

    @Test
    void aFreeAgentOfValue51CostsHalfRoundedUpAndIsAlwaysABargain() {
        TransferPriceRule rule = ruleForPlayersWorth(51);
        Player player = primePlayer();

        int price = rule.freeAgentPriceOf(player);

        assertThat(price).isEqualTo(26);
        assertThat(rule.isBargain(player, price)).isTrue();
    }

    @Test
    void aPriceIsNeverZeroEvenForTheCheapestPlayerAtTheLowestPercent() {
        TransferPriceRule rule = ruleForPlayersWorth(1);
        Player player = primePlayer();

        for (int percent = LOWEST_USER_PERCENT; percent <= HIGHEST_PERCENT; percent += 10) {
            int price = rule.priceOf(player, percent);

            assertThat(price).isEqualTo(profile.minimumPriceThousands());
        }
        assertThat(rule.freeAgentPriceOf(player)).isEqualTo(profile.minimumPriceThousands());
    }

    @Test
    void thePriceFollowsTheValueOfThePlayer() {
        PlayerValuer valuer = PlayerValuer.of(EconomyProfile.defaults().value(), SCALE);
        TransferPriceRule rule = TransferPriceRule.of(profile, valuer);
        int previous = 0;

        for (int level = LEVEL_ZERO; level <= LEVEL_ONE; level += 4) {
            int price = rule.priceOf(playerOf(level, PRIME_AGE, NEUTRAL_GROWTH), 60);

            assertThat(price).isGreaterThanOrEqualTo(previous);
            previous = price;
        }
        int cheapest = rule.priceOf(playerOf(LEVEL_ZERO, PRIME_AGE, NEUTRAL_GROWTH), 60);
        int dearest = rule.priceOf(playerOf(LEVEL_ONE, PRIME_AGE, NEUTRAL_GROWTH), 60);
        assertThat(dearest).isGreaterThan(cheapest);
    }

    @Test
    void withTheNeutralMultiplierNoPriceIsAboveTheValue() {
        PlayerValuer valuer = PlayerValuer.of(EconomyProfile.defaults().value(), SCALE);
        TransferPriceRule rule = TransferPriceRule.of(profile, valuer);

        for (int age = 18; age <= 36; age += 3) {
            for (int level = LEVEL_ZERO; level <= LEVEL_ONE; level += 10) {
                Player player = playerOf(level, age, NEUTRAL_GROWTH);
                int value = valuer.valueOf(player);
                assertNoPriceAboveTheValue(rule, player, value);
            }
        }
    }

    @Test
    void aMultiplierAboveOneRaisesThePrice() {
        TransferPriceRule rule = TransferPriceRule.of(withMultiplier(2.0), valuerWorth(1200));

        int price = rule.priceOf(primePlayer(), 60);

        assertThat(price).isEqualTo(1440);
    }

    @Test
    void theBargainLimitIsRelativeToTheFullPriceWhenTheMultiplierIsNotOne() {
        TransferPriceRule rule = TransferPriceRule.of(withMultiplier(4.0), valuerWorth(1200));
        Player player = primePlayer();

        assertThat(rule.isBargain(player, rule.priceOf(player, 60))).isTrue();
        assertThat(rule.isBargain(player, rule.priceOf(player, 70))).isFalse();
        assertThat(rule.isBargain(player, 3359)).isTrue();
        assertThat(rule.isBargain(player, 3360)).isFalse();
    }

    @Test
    void aPercentOutsideTheListingRangeIsRefused() {
        TransferPriceRule rule = ruleForPlayersWorth(1200);
        Player player = primePlayer();

        assertThatThrownBy(() -> rule.priceOf(player, 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("price percent must be between 1 and 100")
                .hasMessageContaining("found 0");
        assertThatThrownBy(() -> rule.priceOf(player, 101))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("found 101");
    }

    @Test
    void missingCollaboratorsAndPlayersAreRefused() {
        TransferPriceRule rule = ruleForPlayersWorth(1200);

        assertThatNullPointerException().isThrownBy(() -> TransferPriceRule.of(null, valuerWorth(1200)))
                .withMessageContaining("price profile must not be null");
        assertThatNullPointerException().isThrownBy(() -> TransferPriceRule.of(profile, null))
                .withMessageContaining("player valuer must not be null");
        assertThatNullPointerException().isThrownBy(() -> rule.priceOf(null, 60))
                .withMessageContaining("player must not be null");
        assertThatNullPointerException().isThrownBy(() -> rule.isBargain(null, 10))
                .withMessageContaining("player must not be null");
    }

    private void assertNoPriceAboveTheValue(TransferPriceRule rule, Player player, int value) {
        for (int percent = LOWEST_USER_PERCENT; percent <= HIGHEST_PERCENT; percent += 10) {
            int price = rule.priceOf(player, percent);

            assertThat(price).isLessThanOrEqualTo(Math.max(value, profile.minimumPriceThousands()));
        }
    }

    private static PriceProfile withMultiplier(double multiplier) {
        PriceProfile defaults = MarketProfile.defaults().price();
        return new PriceProfile(multiplier, defaults.freeAgentPercent(), defaults.userMinimumPercent(),
                defaults.userMaximumPercent(), defaults.userStepPercent(), defaults.bargainBelowPercent(),
                defaults.minimumPriceThousands(), defaults.priceBandUpperBoundsThousands());
    }

    private TransferPriceRule ruleForPlayersWorth(int value) {
        PlayerValuer valuer = valuerWorth(value);
        return TransferPriceRule.of(profile, valuer);
    }

    private static PlayerValuer valuerWorth(int minimumValue) {
        Map<Integer, Integer> youthPremium = Map.of(18, 10);
        Map<Integer, Integer> ageDiscount = Map.of(40, -10);
        ValueProfile valueProfile = new ValueProfile(minimumValue, minimumValue + 4000, youthPremium, ageDiscount,
                NEUTRAL_GROWTH);
        return PlayerValuer.of(valueProfile, SCALE);
    }

    private static Player primePlayer() {
        return playerOf(LEVEL_ZERO, PRIME_AGE, NEUTRAL_GROWTH);
    }

    private static Player playerOf(int level, int age, int growth) {
        PlayerAttributes attributes = new PlayerAttributes(level, level, level, level, level, level, level, level,
                level);
        DevelopmentTraits traits = new DevelopmentTraits(growth, NEUTRAL_GROWTH);
        return new Player("Rossi", Role.MIDFIELDER, age, attributes, traits);
    }
}
