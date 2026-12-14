package org.tasktelemetry.matchsimulator.league.economy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.dugout.StarScale;
import org.tasktelemetry.matchsimulator.engine.team.DevelopmentTraits;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.PlayerAttributes;
import org.tasktelemetry.matchsimulator.engine.team.Role;

class PlayerValuerTest {

    private static final StarScale SCALE = new StarScale(20, 80);
    private static final int LEVEL_ZERO = 20;
    private static final int LEVEL_HALF = 50;
    private static final int LEVEL_SIXTY_PERCENT = 56;
    private static final int LEVEL_ONE = 80;
    private static final int LEVEL_BEYOND_FIVE_STARS = 100;
    private static final int NEUTRAL_GROWTH = 50;

    private final ValueProfile profile = EconomyProfile.defaults().value();
    private final PlayerValuer valuer = PlayerValuer.of(profile, SCALE);

    @Test
    void aPlayerAtSixtyPercentOfTheScaleInTheMiddleOfTheCareerIsWorthTheSpecExample() {
        Player player = playerOf("Rossi", LEVEL_SIXTY_PERCENT, 26, NEUTRAL_GROWTH);

        int value = valuer.valueOf(player);

        assertThat(value).isEqualTo(792);
    }

    @Test
    void theValueGrowsWithTheLevel() {
        int previous = 0;
        for (int level = LEVEL_ZERO; level <= LEVEL_ONE; level += 4) {
            Player player = playerOf("Rossi", level, 26, NEUTRAL_GROWTH);

            int value = valuer.valueOf(player);

            assertThat(value).isGreaterThan(previous);
            previous = value;
        }
    }

    @Test
    void aYoungPlayerWithHighTalentIsWorthMoreThanOneWithAverageTalent() {
        Player highTalent = playerOf("Alto", LEVEL_HALF, 20, 90);
        Player averageTalent = playerOf("Medio", LEVEL_HALF, 20, NEUTRAL_GROWTH);

        int highValue = valuer.valueOf(highTalent);
        int averageValue = valuer.valueOf(averageTalent);

        assertThat(highValue).isGreaterThan(averageValue);
    }

    @Test
    void aYoungPlayerIsWorthMoreThanAPlayerInTheMiddleOfTheCareerAtTheSameLevel() {
        Player young = playerOf("Giovane", LEVEL_HALF, 20, NEUTRAL_GROWTH);
        Player middle = playerOf("Maturo", LEVEL_HALF, 26, NEUTRAL_GROWTH);

        int youngValue = valuer.valueOf(young);
        int middleValue = valuer.valueOf(middle);

        assertThat(youngValue).isGreaterThan(middleValue);
    }

    @Test
    void theValueFallsWithAgeAfterTheDiscountStarts() {
        Player middle = playerOf("Medio", LEVEL_HALF, 26, NEUTRAL_GROWTH);
        Player thirtyTwo = playerOf("Anziano", LEVEL_HALF, 32, NEUTRAL_GROWTH);
        Player thirtyFour = playerOf("Veterano", LEVEL_HALF, 34, NEUTRAL_GROWTH);

        int middleValue = valuer.valueOf(middle);
        int thirtyTwoValue = valuer.valueOf(thirtyTwo);
        int thirtyFourValue = valuer.valueOf(thirtyFour);

        assertThat(middleValue).isGreaterThan(thirtyTwoValue);
        assertThat(thirtyTwoValue).isGreaterThan(thirtyFourValue);
    }

    @Test
    void thePremiumForYoungPlayersScalesWithTheTalent() {
        Player player = playerOf("Giovane", LEVEL_HALF, 20, 90);

        int value = valuer.valueOf(player);

        assertThat(value).isEqualTo(680);
    }

    @Test
    void theDiscountForMaturePlayersDoesNotDependOnTheTalent() {
        Player lowTalent = playerOf("Basso", LEVEL_HALF, 32, DevelopmentTraits.MIN_VALUE);
        Player highTalent = playerOf("Alto", LEVEL_HALF, 32, DevelopmentTraits.MAX_VALUE);

        int lowValue = valuer.valueOf(lowTalent);
        int highValue = valuer.valueOf(highTalent);

        assertThat(highValue).isEqualTo(lowValue);
    }

    @Test
    void twoPlayersWithTheSameAttributesAndAgeAreWorthTheSameWhateverTheirName() {
        Player first = playerOf("Primo", LEVEL_SIXTY_PERCENT, 27, 60);
        Player second = playerOf("Secondo", LEVEL_SIXTY_PERCENT, 27, 60);

        int firstValue = valuer.valueOf(first);
        int secondValue = valuer.valueOf(second);

        assertThat(firstValue).isEqualTo(secondValue);
    }

    @Test
    void anotherStarScaleChangesTheValue() {
        StarScale anotherScale = new StarScale(30, 90);
        PlayerValuer anotherValuer = PlayerValuer.of(profile, anotherScale);
        Player player = playerOf("Rossi", LEVEL_SIXTY_PERCENT, 26, NEUTRAL_GROWTH);

        int value = valuer.valueOf(player);
        int anotherValue = anotherValuer.valueOf(player);

        assertThat(anotherValue).isNotEqualTo(value);
    }

    @Test
    void theSamePlayerIsAlwaysWorthTheSame() {
        Player player = playerOf("Rossi", LEVEL_SIXTY_PERCENT, 22, 70);

        int first = valuer.valueOf(player);
        int second = valuer.valueOf(player);

        assertThat(second).isEqualTo(first);
    }

    @Test
    void aPlayerAtLevelZeroAtThirtyFourIsWorthTheMinimum() {
        Player player = playerOf("Rossi", LEVEL_ZERO, 34, NEUTRAL_GROWTH);

        int value = valuer.valueOf(player);

        assertThat(value).isEqualTo(profile.minimumThousands());
    }

    @Test
    void aYoungPlayerAtLevelOneWithHighTalentIsWorthAtMostTheMaximum() {
        Player player = playerOf("Rossi", LEVEL_ONE, 19, 100);

        int value = valuer.valueOf(player);

        assertThat(value).isEqualTo(profile.maximumThousands());
    }

    @Test
    void aPlayerBeyondFiveStarsIsWorthTheMaximum() {
        Player player = playerOf("Rossi", LEVEL_BEYOND_FIVE_STARS, 26, NEUTRAL_GROWTH);

        int value = valuer.valueOf(player);

        assertThat(value).isEqualTo(profile.maximumThousands());
    }

    @Test
    void theValueStaysBetweenTheMinimumAndTheMaximumOnAWholeGrid() {
        int[] levels = {1, LEVEL_ZERO, LEVEL_HALF, LEVEL_ONE, LEVEL_BEYOND_FIVE_STARS};
        int[] growths = {DevelopmentTraits.MIN_VALUE, NEUTRAL_GROWTH, DevelopmentTraits.MAX_VALUE};
        for (int age = Player.MIN_AGE; age <= Player.MAX_AGE; age++) {
            for (int level : levels) {
                for (int growth : growths) {
                    Player player = playerOf("Rossi", level, age, growth);

                    int value = valuer.valueOf(player);

                    assertThat(value).isBetween(profile.minimumThousands(), profile.maximumThousands());
                }
            }
        }
    }

    @Test
    void theLevelFractionIsLimitedBetweenZeroAndOnePointTwo() {
        Player below = playerOf("Basso", 1, 26, NEUTRAL_GROWTH);
        Player above = playerOf("Alto", LEVEL_BEYOND_FIVE_STARS, 26, NEUTRAL_GROWTH);
        Player half = playerOf("Medio", LEVEL_HALF, 26, NEUTRAL_GROWTH);

        assertThat(valuer.levelFractionOf(below)).isEqualTo(0.0);
        assertThat(valuer.levelFractionOf(above)).isEqualTo(1.2);
        assertThat(valuer.levelFractionOf(half)).isEqualTo(0.5);
    }

    @Test
    void theNullInputsAreRefused() {
        assertThatNullPointerException().isThrownBy(() -> PlayerValuer.of(null, SCALE));
        assertThatNullPointerException().isThrownBy(() -> PlayerValuer.of(profile, null));
    }

    private Player playerOf(String name, int level, int age, int growth) {
        PlayerAttributes attributes = new PlayerAttributes(level, level, level, level, level, level, level, level,
                level);
        DevelopmentTraits traits = new DevelopmentTraits(growth, NEUTRAL_GROWTH);
        return new Player(name, Role.MIDFIELDER, age, attributes, traits);
    }
}
