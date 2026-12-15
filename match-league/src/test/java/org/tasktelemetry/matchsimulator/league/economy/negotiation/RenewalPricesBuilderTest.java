package org.tasktelemetry.matchsimulator.league.economy.negotiation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.dugout.StarScale;
import org.tasktelemetry.matchsimulator.engine.team.DevelopmentTraits;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.PlayerAttributes;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.league.economy.DemandMotive;
import org.tasktelemetry.matchsimulator.league.economy.DemandReason;
import org.tasktelemetry.matchsimulator.league.economy.EconomyProfile;
import org.tasktelemetry.matchsimulator.league.economy.PlayerContract;
import org.tasktelemetry.matchsimulator.league.economy.PlayerValuer;
import org.tasktelemetry.matchsimulator.league.economy.PreferredTermRule;
import org.tasktelemetry.matchsimulator.league.economy.RenewalDemandCalculator;
import org.tasktelemetry.matchsimulator.league.economy.ValueProfile;
import org.tasktelemetry.matchsimulator.league.leaders.GroupPodium;
import org.tasktelemetry.matchsimulator.league.leaders.ScorerRow;
import org.tasktelemetry.matchsimulator.league.leaders.SeasonPodiums;
import org.tasktelemetry.matchsimulator.league.rating.PlayerKey;

class RenewalPricesBuilderTest {

    private static final StarScale SCALE = new StarScale(20, 80);
    private static final String TEAM = "Rovers";
    private static final String PLAYER_NAME = "Rossi";
    private static final PlayerKey KEY = new PlayerKey(TEAM, PLAYER_NAME);
    private static final int LOWEST_LEVEL = 1;
    private static final int NEUTRAL_GROWTH = 50;
    private static final int TOP_GROWTH = 100;
    private static final int YOUNG_AGE = 22;
    private static final int FIRST_NOT_YOUNG_AGE = 23;
    private static final int MIDDLE_AGE = 26;
    private static final int MATURE_AGE = 30;
    private static final int VETERAN_AGE = 33;

    private final EconomyProfile economy = EconomyProfile.defaults();
    private final NegotiationProfile negotiation = NegotiationProfile.defaults();
    private final PlayerValuer valuer = PlayerValuer.of(thousandValue(), SCALE);

    @Test
    void theSpecificationExampleGivesTheListedPrices() {
        Player player = playerOf(MIDDLE_AGE, NEUTRAL_GROWTH);

        RenewalPrices prices = pricesFor(player, 600);

        assertThat(prices.preferredYears()).isEqualTo(2);
        assertThat(prices.motives()).isEmpty();
        assertThat(prices.priceFor(2)).isEqualTo(new TermPrice(2, 940, 1008));
        assertThat(prices.priceFor(1)).isEqualTo(new TermPrice(1, 1020, 1104));
        assertThat(prices.priceFor(3)).isEqualTo(new TermPrice(3, 1020, 1104));
    }

    @Test
    void thePricesFollowTheOrderOfTheYears() {
        Player player = playerOf(MIDDLE_AGE, NEUTRAL_GROWTH);

        RenewalPrices prices = pricesFor(player, 600);

        assertThat(prices.terms()).extracting(TermPrice::years).containsExactly(1, 2, 3);
    }

    @Test
    void theDurationMotiveStaysOutsideTheCapOfTheOtherMotives() {
        Player player = playerOf(YOUNG_AGE, TOP_GROWTH);
        SeasonPodiums podiums = podiumsWithWinner();

        RenewalPrices prices = pricesFor(player, 800, podiums, AttachmentBook.EMPTY);

        assertThat(prices.preferredYears()).isEqualTo(1);
        assertThat(prices.priceFor(1)).isEqualTo(new TermPrice(1, 1336, 1443));
        assertThat(prices.priceFor(2)).isEqualTo(new TermPrice(2, 1432, 1558));
        assertThat(prices.priceFor(3)).isEqualTo(new TermPrice(3, 1528, 1674));
    }

    @Test
    void theMotivesOfTheOtherCausesAreLimitedByTheCapWhileTheDurationIsAddedAfterIt() {
        Player player = playerOf(YOUNG_AGE, TOP_GROWTH);
        SeasonPodiums podiums = podiumsWithWinner();
        AttachmentBook attachments = attachmentsOf(new Attachment(0, 30));

        RenewalPrices prices = pricesFor(player, 800, podiums, attachments);

        assertThat(prices.priceFor(1)).isEqualTo(new TermPrice(1, 1420, 1544));
        assertThat(prices.priceFor(2)).isEqualTo(new TermPrice(2, 1516, 1659));
        assertThat(prices.priceFor(3)).isEqualTo(new TermPrice(3, 1612, 1774));
    }

    @Test
    void theBaseMotivesAreTheOnesOfThePreferredTermWithTheAttachmentAndWithoutTheDuration() {
        Player player = playerOf(YOUNG_AGE, TOP_GROWTH);
        SeasonPodiums podiums = podiumsWithWinner();
        AttachmentBook attachments = attachmentsOf(new Attachment(0, 30));

        RenewalPrices prices = pricesFor(player, 800, podiums, attachments);

        assertThat(prices.motives()).containsExactly(
                new DemandMotive(DemandReason.RISING_TALENT, 10),
                new DemandMotive(DemandReason.SEASON_WINNER, 8),
                new DemandMotive(DemandReason.LITTLE_PLAYING_TIME, 5),
                new DemandMotive(DemandReason.OUTGROWN_TEAM, 5));
    }

    @Test
    void withoutAttachmentNoMotiveIsAddedToTheOnesOfTheDemand() {
        Player player = playerOf(YOUNG_AGE, TOP_GROWTH);
        SeasonPodiums podiums = podiumsWithWinner();
        PlayerKey anotherPlayer = new PlayerKey(TEAM, "Verdi");
        AttachmentBook attachmentsOfAnotherPlayer = AttachmentBook.EMPTY.with(anotherPlayer, new Attachment(0, 30));

        RenewalPrices withEmptyBook = pricesFor(player, 800, podiums, AttachmentBook.EMPTY);
        RenewalPrices withAnotherPlayer = pricesFor(player, 800, podiums, attachmentsOfAnotherPlayer);

        assertThat(withEmptyBook.motives()).containsExactly(
                new DemandMotive(DemandReason.RISING_TALENT, 10),
                new DemandMotive(DemandReason.SEASON_WINNER, 8));
        assertThat(withAnotherPlayer).isEqualTo(withEmptyBook);
    }

    @Test
    void thePriceNeverDecreasesWithTheDistanceFromThePreferredTerm() {
        int[] ages = {YOUNG_AGE, MIDDLE_AGE, MATURE_AGE};
        int[] salaries = {300, 500, 800, 1000, 1200};
        for (int age : ages) {
            for (int salary : salaries) {
                Player player = playerOf(age, NEUTRAL_GROWTH);

                RenewalPrices prices = pricesFor(player, salary);

                assertPricesDoNotDecreaseWithDistance(prices);
            }
        }
    }

    @Test
    void theLongDealDiscountOfAMaturePlayerIsTheSameForEveryTerm() {
        Player player = playerOf(MATURE_AGE, NEUTRAL_GROWTH);

        RenewalPrices prices = pricesFor(player, 600);

        assertThat(prices.preferredYears()).isEqualTo(3);
        assertThat(prices.motives()).containsExactly(new DemandMotive(DemandReason.LONG_DEAL_DISCOUNT, -8));
        assertThat(prices.priceFor(3)).isEqualTo(new TermPrice(3, 860, 912));
        assertThat(prices.priceFor(2)).isEqualTo(new TermPrice(2, 940, 1008));
        assertThat(prices.priceFor(1)).isEqualTo(new TermPrice(1, 1020, 1104));
    }

    @Test
    void aSatisfiedPlayerAsksTheCurrentSalaryAtThePreferredTerm() {
        Player player = playerOf(MIDDLE_AGE, NEUTRAL_GROWTH);

        RenewalPrices prices = pricesFor(player, 1000);

        assertThat(prices.priceFor(prices.preferredYears())).isEqualTo(new TermPrice(2, 1000, 1000));
    }

    @Test
    void aTermFarFromThePreferredOneCanLeaveTheToleranceAndAskMore() {
        Player player = playerOf(FIRST_NOT_YOUNG_AGE, NEUTRAL_GROWTH);

        RenewalPrices prices = pricesFor(player, 1000);

        assertThat(prices.preferredYears()).isEqualTo(1);
        assertThat(prices.priceFor(1)).isEqualTo(new TermPrice(1, 1000, 1000));
        assertThat(prices.priceFor(2)).isEqualTo(new TermPrice(2, 1000, 1000));
        assertThat(prices.priceFor(3)).isEqualTo(new TermPrice(3, 1060, 1072));
    }

    @Test
    void theMinimumIsNeverBelowTheFloorOfTheValue() {
        TermDistanceProfile fullValueFloor = new TermDistanceProfile(8, 100);
        Player player = playerOf(VETERAN_AGE, NEUTRAL_GROWTH);

        RenewalPrices prices = pricesWith(fullValueFloor, player, 1100);

        assertThat(prices.preferredYears()).isEqualTo(3);
        assertThat(prices.priceFor(3)).isEqualTo(new TermPrice(3, 1000, 1100));
    }

    @Test
    void theFloorNeverRisesAboveTheCurrentSalary() {
        TermDistanceProfile fullValueFloor = new TermDistanceProfile(8, 100);
        Player player = playerOf(VETERAN_AGE, NEUTRAL_GROWTH);

        RenewalPrices prices = pricesWith(fullValueFloor, player, 900);

        assertThat(prices.priceFor(3)).isEqualTo(new TermPrice(3, 900, 900));
    }

    @Test
    void theOpeningRequestIsNeverBelowTheMinimum() {
        int[] ages = {YOUNG_AGE, MIDDLE_AGE, VETERAN_AGE};
        int[] salaries = {100, 700, 1000, 1500};
        for (int age : ages) {
            for (int salary : salaries) {
                Player player = playerOf(age, NEUTRAL_GROWTH);

                RenewalPrices prices = pricesFor(player, salary);

                assertThat(prices.terms()).allSatisfy(term ->
                        assertThat(term.openingRequestThousands()).isGreaterThanOrEqualTo(term.minimumThousands()));
            }
        }
    }

    @Test
    void theSameInputGivesTheSamePrices() {
        Player player = playerOf(YOUNG_AGE, TOP_GROWTH);
        SeasonPodiums podiums = podiumsWithWinner();
        AttachmentBook attachments = attachmentsOf(new Attachment(80, -10));

        RenewalPrices first = pricesFor(player, 800, podiums, attachments);
        RenewalPrices second = pricesFor(player, 800, podiums, attachments);

        assertThat(second).isEqualTo(first);
    }

    @Test
    void theNullInputsAreRefused() {
        Player player = playerOf(MIDDLE_AGE, NEUTRAL_GROWTH);
        PlayerContract contract = new PlayerContract(600, 1);
        RenewalPricesBuilder builder = builderWith(negotiation.term());
        SeasonPodiums podiums = SeasonPodiums.none();

        assertThatNullPointerException().isThrownBy(() -> builder.build(null, contract, podiums, TEAM,
                AttachmentBook.EMPTY, KEY));
        assertThatNullPointerException().isThrownBy(() -> builder.build(player, null, podiums, TEAM,
                AttachmentBook.EMPTY, KEY));
        assertThatNullPointerException().isThrownBy(() -> builder.build(player, contract, null, TEAM,
                AttachmentBook.EMPTY, KEY));
        assertThatNullPointerException().isThrownBy(() -> builder.build(player, contract, podiums, null,
                AttachmentBook.EMPTY, KEY));
        assertThatNullPointerException().isThrownBy(() -> builder.build(player, contract, podiums, TEAM, null,
                KEY));
        assertThatNullPointerException().isThrownBy(() -> builder.build(player, contract, podiums, TEAM,
                AttachmentBook.EMPTY, null));
    }

    private void assertPricesDoNotDecreaseWithDistance(RenewalPrices prices) {
        int preferredYears = prices.preferredYears();
        Comparator<TermPrice> byDistance = Comparator.comparingInt(term -> Math.abs(term.years() - preferredYears));
        List<TermPrice> terms = prices.terms().stream()
                .sorted(byDistance)
                .toList();
        for (int index = 1; index < terms.size(); index++) {
            TermPrice nearer = terms.get(index - 1);
            TermPrice farther = terms.get(index);
            assertThat(farther.minimumThousands()).isGreaterThanOrEqualTo(nearer.minimumThousands());
            assertThat(farther.openingRequestThousands()).isGreaterThanOrEqualTo(nearer.openingRequestThousands());
        }
    }

    private RenewalPrices pricesFor(Player player, int salaryThousands) {
        return pricesFor(player, salaryThousands, SeasonPodiums.none(), AttachmentBook.EMPTY);
    }

    private RenewalPrices pricesFor(Player player, int salaryThousands, SeasonPodiums podiums,
            AttachmentBook attachments) {
        RenewalPricesBuilder builder = builderWith(negotiation.term());
        PlayerContract contract = new PlayerContract(salaryThousands, 1);
        return builder.build(player, contract, podiums, TEAM, attachments, KEY);
    }

    private RenewalPrices pricesWith(TermDistanceProfile termProfile, Player player, int salaryThousands) {
        RenewalPricesBuilder builder = builderWith(termProfile);
        PlayerContract contract = new PlayerContract(salaryThousands, 1);
        return builder.build(player, contract, SeasonPodiums.none(), TEAM, AttachmentBook.EMPTY, KEY);
    }

    private RenewalPricesBuilder builderWith(TermDistanceProfile termProfile) {
        RenewalDemandCalculator calculator = RenewalDemandCalculator.of(economy.demand(), valuer);
        PreferredTermRule preferredTermRule = PreferredTermRule.of(economy.term(), valuer);
        TermDistanceRule termDistanceRule = TermDistanceRule.of(termProfile);
        AttachmentRule attachmentRule = AttachmentRule.of(negotiation.attachment());
        return RenewalPricesBuilder.of(calculator, valuer, preferredTermRule, termDistanceRule, attachmentRule,
                termProfile);
    }

    private ValueProfile thousandValue() {
        Map<Integer, Integer> youthPremiumByAge = new LinkedHashMap<>();
        youthPremiumByAge.put(YOUNG_AGE, 10);
        Map<Integer, Integer> ageDiscountByAge = new LinkedHashMap<>();
        ageDiscountByAge.put(Player.MAX_AGE, -10);
        return new ValueProfile(1000, 5000, youthPremiumByAge, ageDiscountByAge, 50);
    }

    private AttachmentBook attachmentsOf(Attachment attachment) {
        return AttachmentBook.EMPTY.with(KEY, attachment);
    }

    private SeasonPodiums podiumsWithWinner() {
        ScorerRow winner = new ScorerRow(1, KEY, 10, 2000, 30);
        GroupPodium group = new GroupPodium("A", 0, List.of(winner), List.of());
        return new SeasonPodiums(List.of(group));
    }

    private Player playerOf(int age, int growth) {
        int level = LOWEST_LEVEL;
        PlayerAttributes attributes = new PlayerAttributes(level, level, level, level, level, level, level, level,
                level);
        DevelopmentTraits traits = new DevelopmentTraits(growth, NEUTRAL_GROWTH);
        return new Player(PLAYER_NAME, Role.MIDFIELDER, age, attributes, traits);
    }
}
