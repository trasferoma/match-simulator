package org.tasktelemetry.matchsimulator.league.economy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.league.model.TeamTier;

class EconomyProfileTest {

    private final EconomyProfile defaults = EconomyProfile.defaults();

    private static Map<Integer, Integer> oneAge(int age, int percent) {
        Map<Integer, Integer> byAge = new LinkedHashMap<>();
        byAge.put(age, percent);
        return byAge;
    }

    private static Map<TeamTier, ClubSize> sizes() {
        Map<TeamTier, ClubSize> sizes = new LinkedHashMap<>();
        sizes.put(TeamTier.STRONG, ClubSize.LARGE);
        sizes.put(TeamTier.MEDIUM, ClubSize.MEDIUM);
        sizes.put(TeamTier.WEAK, ClubSize.SMALL);
        return sizes;
    }

    private static Map<ClubSize, Integer> margins() {
        Map<ClubSize, Integer> margins = new LinkedHashMap<>();
        margins.put(ClubSize.SMALL, 10);
        margins.put(ClubSize.MEDIUM, 25);
        margins.put(ClubSize.LARGE, 50);
        return margins;
    }

    private static Map<ClubSize, Double> multipliers() {
        Map<ClubSize, Double> multipliers = new LinkedHashMap<>();
        multipliers.put(ClubSize.SMALL, 0.5);
        multipliers.put(ClubSize.MEDIUM, 1.0);
        multipliers.put(ClubSize.LARGE, 1.9);
        return multipliers;
    }

    private static ClubFinanceProfile clubsWith(Map<TeamTier, ClubSize> sizes, Map<ClubSize, Integer> margins,
            List<Integer> shares, List<Map<ClubSize, Double>> multipliers, int kept) {
        return new ClubFinanceProfile(sizes, margins, shares, multipliers, kept, 25);
    }

    @Test
    void theValueDefaultsAreTheOnesOfTheSpecification() {
        ValueProfile value = defaults.value();

        assertThat(value.minimumThousands()).isEqualTo(50);
        assertThat(value.maximumThousands()).isEqualTo(5000);
        assertThat(value.talentWeight()).isEqualTo(50);
        assertThat(value.youthPremiumByAge().get(23)).isPositive();
        assertThat(value.youthPremiumByAge()).doesNotContainKey(26);
        assertThat(value.ageDiscountByAge().get(34)).isNegative();
        assertThat(value.ageDiscountByAge()).doesNotContainKey(26);
    }

    @Test
    void theTermDefaultsAreTheOnesOfTheSpecification() {
        TermProfile term = defaults.term();

        assertThat(term.youngestAgeForOneYear()).isEqualTo(23);
        assertThat(term.matureAge()).isEqualTo(29);
        assertThat(term.strongLevelFraction()).isEqualTo(0.7);
        assertThat(term.initialShiftWeights()).containsExactly(20, 30, 50);
        assertThat(term.initialSalaryVariationPercent()).isEqualTo(15);
    }

    @Test
    void theDemandDefaultsAreTheOnesOfTheSpecification() {
        DemandProfile demand = defaults.demand();

        assertThat(demand.tolerancePercent()).isEqualTo(10);
        assertThat(demand.marginPercent()).isEqualTo(20);
        assertThat(demand.maxCutPercent()).isEqualTo(10);
        assertThat(demand.motiveCapPercent()).isEqualTo(25);
        assertThat(demand.risingTalentMaxAge()).isEqualTo(23);
        assertThat(demand.risingTalentMinGrowth()).isEqualTo(50);
        assertThat(demand.risingTalentMaxPercent()).isEqualTo(10);
        assertThat(demand.longDealMatureAge()).isEqualTo(29);
        assertThat(demand.winnerPercent()).isEqualTo(8);
        assertThat(demand.podiumPercent()).isEqualTo(4);
        assertThat(demand.longDealDiscountPercentPerYear()).isEqualTo(4);
        assertThat(demand.veteranAge()).isEqualTo(33);
        assertThat(demand.veteranPercent()).isEqualTo(5);
    }

    @Test
    void theClubDefaultsAreTheCalibratedOnes() {
        ClubFinanceProfile clubs = defaults.clubs();

        assertThat(clubs.sizeOf(TeamTier.STRONG)).isEqualTo(ClubSize.LARGE);
        assertThat(clubs.sizeOf(TeamTier.MEDIUM)).isEqualTo(ClubSize.MEDIUM);
        assertThat(clubs.sizeOf(TeamTier.WEAK)).isEqualTo(ClubSize.SMALL);
        assertThat(clubs.openingMarginPercentOf(ClubSize.SMALL)).isEqualTo(10);
        assertThat(clubs.openingMarginPercentOf(ClubSize.MEDIUM)).isEqualTo(25);
        assertThat(clubs.openingMarginPercentOf(ClubSize.LARGE)).isEqualTo(50);
        assertThat(clubs.multiplierOf(1, ClubSize.SMALL)).isEqualTo(0.75);
        assertThat(clubs.multiplierOf(1, ClubSize.MEDIUM)).isEqualTo(1.0);
        assertThat(clubs.multiplierOf(1, ClubSize.LARGE)).isEqualTo(1.6);
        assertThat(clubs.seriesShareOf(1)).isEqualTo(29800);
        assertThat(clubs.seriesShareOf(2)).isEqualTo(13900);
        assertThat(clubs.seriesShareOf(3)).isEqualTo(6600);
        assertThat(clubs.keptMovements()).isEqualTo(30);
        assertThat(clubs.cashCapPercentOfPayroll()).isEqualTo(25);
    }

    @Test
    void aSeriesBeyondTheLastOfTheListReusesTheLast() {
        assertThat(defaults.clubs().seriesShareOf(4)).isEqualTo(6600);
        assertThat(defaults.revenue().baseGateOf(7)).isEqualTo(90);
    }

    @Test
    void theSeriesIncomeIsTheShareOfTheSeriesTimesTheMultiplierOfTheSize() {
        ClubFinanceProfile clubs = defaults.clubs();

        assertThat(clubs.seriesIncomeOf(1, ClubSize.MEDIUM)).isEqualTo(29800);
        assertThat(clubs.seriesIncomeOf(2, ClubSize.LARGE)).isEqualTo(15290);
        assertThat(clubs.seriesIncomeOf(3, ClubSize.SMALL)).isEqualTo(5940);
    }

    @Test
    void theSizeMultiplierFollowsTheSeriesAndASeriesBeyondTheLastReusesTheLast() {
        ClubFinanceProfile clubs = defaults.clubs();

        assertThat(clubs.multiplierOf(2, ClubSize.LARGE)).isEqualTo(1.1);
        assertThat(clubs.multiplierOf(2, ClubSize.LARGE)).isNotEqualTo(clubs.multiplierOf(1, ClubSize.LARGE));
        assertThat(clubs.multiplierOf(4, ClubSize.LARGE)).isEqualTo(clubs.multiplierOf(3, ClubSize.LARGE));
    }

    @Test
    void theSameMultipliersForEverySeriesGiveTheSameMultiplierInEverySeries() {
        List<Map<ClubSize, Double>> sameForEverySeries = List.of(multipliers(), multipliers(), multipliers());
        ClubFinanceProfile clubs = clubsWith(sizes(), margins(), List.of(100, 100, 100), sameForEverySeries, 30);

        for (int seriesRank = 1; seriesRank <= 3; seriesRank++) {
            assertThat(clubs.multiplierOf(seriesRank, ClubSize.LARGE)).isEqualTo(1.9);
            assertThat(clubs.seriesIncomeOf(seriesRank, ClubSize.LARGE)).isEqualTo(190);
        }
    }

    @Test
    void everySeriesNeedsAMultiplierForEverySizeAndTheListCannotBeEmpty() {
        Map<ClubSize, Double> missingLarge = multipliers();
        missingLarge.remove(ClubSize.LARGE);
        List<Integer> shares = List.of(19000, 7500);

        assertThatIllegalArgumentException()
                .isThrownBy(() -> clubsWith(sizes(), margins(), shares, List.of(), 30))
                .withMessageContaining("size multiplier by series rank must not be empty");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> clubsWith(sizes(), margins(), shares, List.of(multipliers(), missingLarge), 30))
                .withMessageContaining("size multiplier must have a value for LARGE");
    }

    @Test
    void aSeriesRankBelowOneIsRefused() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> defaults.clubs().seriesShareOf(0))
                .withMessageContaining("series rank must be positive")
                .withMessageContaining("found 0");
    }

    @Test
    void theRevenueDefaultsAreTheCalibratedOnes() {
        RevenueProfile revenue = defaults.revenue();

        assertThat(revenue.baseGateOf(1)).isEqualTo(520);
        assertThat(revenue.baseGateOf(2)).isEqualTo(241);
        assertThat(revenue.baseGateOf(3)).isEqualTo(90);
        assertThat(revenue.positionMaxPercent()).isEqualTo(15);
        assertThat(revenue.streakPercentPerWin()).isEqualTo(2.5);
        assertThat(revenue.streakMaxPercent()).isEqualTo(10);
        assertThat(revenue.rivalryPercent()).isEqualTo(20);
        assertThat(revenue.totalCapPercent()).isEqualTo(40);
        assertThat(revenue.rivalryRounds()).isEqualTo(6);
        assertThat(revenue.rivalryZoneExtraPositions()).isEqualTo(2);
        assertThat(revenue.rivalryPointsGap()).isEqualTo(3);
    }

    @Test
    void theRenewalPolicyDefaultsAreTheOnesOfTheSpecification() {
        RenewalPolicyProfile renewal = defaults.renewal();

        assertThat(renewal.startersConsidered()).isEqualTo(14);
        assertThat(renewal.maximumAge()).isEqualTo(33);
        assertThat(renewal.replacementSalaryEstimateThousands()).isEqualTo(100);
    }

    @Test
    void theValueProfileRefusesAZeroMinimumAndAMaximumNotAboveIt() {
        Map<Integer, Integer> premium = oneAge(20, 10);
        Map<Integer, Integer> discount = oneAge(34, -10);

        assertThatIllegalArgumentException()
                .isThrownBy(() -> new ValueProfile(0, 5000, premium, discount, 50))
                .withMessageContaining("minimum value must be positive")
                .withMessageContaining("found 0");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new ValueProfile(50, 50, premium, discount, 50))
                .withMessageContaining("maximum value must be above the minimum 50");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new ValueProfile(50, 5000, premium, discount, 0))
                .withMessageContaining("talent weight must be positive");
    }

    @Test
    void theAgeTablesNeedPositivePremiumsNegativeDiscountsAndPlayerAges() {
        Map<Integer, Integer> premium = oneAge(20, 10);
        Map<Integer, Integer> discount = oneAge(34, -10);
        Map<Integer, Integer> noPremium = oneAge(20, 0);
        Map<Integer, Integer> positiveDiscount = oneAge(34, 10);
        Map<Integer, Integer> totalDiscount = oneAge(34, -100);
        Map<Integer, Integer> tooYoung = oneAge(10, 10);

        assertThatIllegalArgumentException()
                .isThrownBy(() -> new ValueProfile(50, 5000, noPremium, discount, 50))
                .withMessageContaining("youth premium percent must be positive");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new ValueProfile(50, 5000, premium, positiveDiscount, 50))
                .withMessageContaining("age discount percent at age 34")
                .withMessageContaining("found 10");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new ValueProfile(50, 5000, premium, totalDiscount, 50))
                .withMessageContaining("found -100");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new ValueProfile(50, 5000, tooYoung, discount, 50))
                .withMessageContaining("youth premium by age has the age 10");
    }

    @Test
    void theTermProfileRefusesWeightsNotSummingToOneHundredAndAMatureAgeNotAfterTheYoung() {
        List<Integer> weights = List.of(20, 30, 50);
        List<Integer> short80 = List.of(20, 30, 30);

        assertThatIllegalArgumentException()
                .isThrownBy(() -> new TermProfile(23, 29, 0.7, short80, 15))
                .withMessageContaining("must sum to 100")
                .withMessageContaining("found 80");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new TermProfile(23, 23, 0.7, weights, 15))
                .withMessageContaining("mature age must be above 23");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new TermProfile(23, 29, 1.5, weights, 15))
                .withMessageContaining("strong level fraction")
                .withMessageContaining("found 1.5");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new TermProfile(23, 29, 0.7, weights, 0))
                .withMessageContaining("initial salary variation percent must be positive");
    }

    @Test
    void theDemandProfileRefusesNegativeToleranceAndMarginAndANonPositiveCap() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> demandWith(-1, 20, 10, 25))
                .withMessageContaining("tolerance percent must not be negative")
                .withMessageContaining("found -1");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> demandWith(10, -1, 10, 25))
                .withMessageContaining("margin percent must not be negative");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> demandWith(10, 20, 10, 0))
                .withMessageContaining("motive cap percent must be positive");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> demandWith(10, 20, 100, 25))
                .withMessageContaining("max cut percent must be at most 99");
    }

    private static DemandProfile demandWith(int tolerance, int margin, int maxCut, int cap) {
        return new DemandProfile(tolerance, margin, maxCut, cap, 23, 50, 10, 8, 4, 29, 4, 33, 5);
    }

    @Test
    void theClubFinanceProfileRefusesIncompleteMapsAndNonPositiveValues() {
        Map<TeamTier, ClubSize> missingTier = sizes();
        missingTier.remove(TeamTier.WEAK);
        Map<ClubSize, Integer> missingSize = margins();
        missingSize.remove(ClubSize.LARGE);
        Map<ClubSize, Double> zeroMultiplier = multipliers();
        zeroMultiplier.put(ClubSize.SMALL, 0.0);
        List<Integer> shares = List.of(19000, 7500, 3700);

        assertThatIllegalArgumentException()
                .isThrownBy(() -> clubsWith(missingTier, margins(), shares, List.of(multipliers()), 30))
                .withMessageContaining("size by tier must have a value for WEAK");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> clubsWith(sizes(), missingSize, shares, List.of(multipliers()), 30))
                .withMessageContaining("opening margin by size must have a value for LARGE");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> clubsWith(sizes(), margins(), shares, List.of(zeroMultiplier), 30))
                .withMessageContaining("size multiplier must be positive")
                .withMessageContaining("found 0.0");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> clubsWith(sizes(), margins(), List.of(), List.of(multipliers()), 30))
                .withMessageContaining("series share must not be empty");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> clubsWith(sizes(), margins(), List.of(100, 0), List.of(multipliers()), 30))
                .withMessageContaining("series share must be positive");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> clubsWith(sizes(), margins(), shares, List.of(multipliers()), 0))
                .withMessageContaining("kept movements must be positive");
    }

    @Test
    void theClubFinanceMapsCannotBeChangedFromOutside() {
        Map<TeamTier, ClubSize> sizes = defaults.clubs().sizeByTier();

        assertThatThrownBy(() -> sizes.put(TeamTier.WEAK, ClubSize.LARGE))
                .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void theRevenueProfileRefusesNonPositiveBasesAndCapAndNegativeFactors() {
        List<Integer> gates = List.of(330, 130, 50);

        assertThatIllegalArgumentException()
                .isThrownBy(() -> revenueWith(List.of(330, 0), 15, 40, 6))
                .withMessageContaining("base gate must be positive");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> revenueWith(gates, -1, 40, 6))
                .withMessageContaining("position max percent must not be negative");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> revenueWith(gates, 15, 0, 6))
                .withMessageContaining("total cap percent must be positive");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> revenueWith(gates, 15, 40, 0))
                .withMessageContaining("rivalry rounds must be positive");
    }

    private static RevenueProfile revenueWith(List<Integer> gates, int positionMax, int cap, int rounds) {
        return new RevenueProfile(gates, positionMax, 2.5, 10, 20, cap, rounds, 2, 3);
    }

    @Test
    void theRenewalPolicyProfileRefusesNonPositiveValues() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new RenewalPolicyProfile(0, 33, 100))
                .withMessageContaining("starters considered must be positive");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new RenewalPolicyProfile(14, 33, 0))
                .withMessageContaining("replacement salary estimate must be positive")
                .withMessageContaining("found 0");
    }
}
