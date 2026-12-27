package org.tasktelemetry.matchsimulator.league.economy;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.league.model.TeamTier;

public record EconomyProfile(
        ValueProfile value,
        TermProfile term,
        DemandProfile demand,
        ClubFinanceProfile clubs,
        RevenueProfile revenue,
        RenewalPolicyProfile renewal) {

    public EconomyProfile {
        Objects.requireNonNull(value, "value profile must not be null");
        Objects.requireNonNull(term, "term profile must not be null");
        Objects.requireNonNull(demand, "demand profile must not be null");
        Objects.requireNonNull(clubs, "club finance profile must not be null");
        Objects.requireNonNull(revenue, "revenue profile must not be null");
        Objects.requireNonNull(renewal, "renewal policy profile must not be null");
    }

    public static EconomyProfile defaults() {
        ValueProfile value = defaultValue();
        TermProfile term = defaultTerm();
        DemandProfile demand = defaultDemand();
        ClubFinanceProfile clubs = defaultClubs();
        RevenueProfile revenue = defaultRevenue();
        RenewalPolicyProfile renewal = defaultRenewal();
        return new EconomyProfile(value, term, demand, clubs, revenue, renewal);
    }

    private static ValueProfile defaultValue() {
        int minimumThousands = 50;
        int maximumThousands = 5000;
        Map<Integer, Integer> youthPremiumByAge = defaultYouthPremiumByAge();
        Map<Integer, Integer> ageDiscountByAge = defaultAgeDiscountByAge();
        int talentWeight = 50;
        return new ValueProfile(minimumThousands, maximumThousands, youthPremiumByAge, ageDiscountByAge,
                talentWeight);
    }

    private static Map<Integer, Integer> defaultYouthPremiumByAge() {
        Map<Integer, Integer> premiumByAge = new LinkedHashMap<>();
        premiumByAge.put(15, 40);
        premiumByAge.put(16, 40);
        premiumByAge.put(17, 35);
        premiumByAge.put(18, 30);
        premiumByAge.put(19, 25);
        premiumByAge.put(20, 20);
        premiumByAge.put(21, 15);
        premiumByAge.put(22, 10);
        premiumByAge.put(23, 5);
        return premiumByAge;
    }

    private static Map<Integer, Integer> defaultAgeDiscountByAge() {
        int firstDiscountedAge = 30;
        int discountPercentPerAge = 5;
        Map<Integer, Integer> discountByAge = new LinkedHashMap<>();
        for (int age = firstDiscountedAge; age <= Player.MAX_AGE; age++) {
            int yearsDiscounted = age - firstDiscountedAge + 1;
            discountByAge.put(age, -discountPercentPerAge * yearsDiscounted);
        }
        return discountByAge;
    }

    private static TermProfile defaultTerm() {
        int youngestAgeForOneYear = 23;
        int matureAge = 29;
        double strongLevelFraction = 0.7;
        List<Integer> initialShiftWeights = List.of(20, 30, 50);
        int initialSalaryVariationPercent = 15;
        return new TermProfile(youngestAgeForOneYear, matureAge, strongLevelFraction, initialShiftWeights,
                initialSalaryVariationPercent);
    }

    private static DemandProfile defaultDemand() {
        int tolerancePercent = 10;
        int marginPercent = 20;
        int maxCutPercent = 10;
        int motiveCapPercent = 25;
        int risingTalentMaxAge = 23;
        int risingTalentMinGrowth = 50;
        int risingTalentMaxPercent = 10;
        int winnerPercent = 8;
        int podiumPercent = 4;
        int longDealMatureAge = 29;
        int longDealDiscountPercentPerYear = 4;
        int veteranAge = 33;
        int veteranPercent = 5;
        return new DemandProfile(tolerancePercent, marginPercent, maxCutPercent, motiveCapPercent,
                risingTalentMaxAge, risingTalentMinGrowth, risingTalentMaxPercent, winnerPercent, podiumPercent,
                longDealMatureAge, longDealDiscountPercentPerYear, veteranAge, veteranPercent);
    }

    private static ClubFinanceProfile defaultClubs() {
        Map<TeamTier, ClubSize> sizeByTier = defaultSizeByTier();
        Map<ClubSize, Integer> openingMarginPercentBySize = defaultOpeningMarginPercentBySize();
        List<Integer> seriesShareBySeriesRank = List.of(29800, 13900, 6600);
        List<Map<ClubSize, Double>> sizeMultiplierBySeriesRank = defaultSizeMultiplierBySeriesRank();
        int keptMovements = 30;
        int cashCapPercentOfPayroll = 25;
        return new ClubFinanceProfile(sizeByTier, openingMarginPercentBySize, seriesShareBySeriesRank,
                sizeMultiplierBySeriesRank, keptMovements, cashCapPercentOfPayroll);
    }

    private static Map<TeamTier, ClubSize> defaultSizeByTier() {
        Map<TeamTier, ClubSize> sizeByTier = new LinkedHashMap<>();
        sizeByTier.put(TeamTier.STRONG, ClubSize.LARGE);
        sizeByTier.put(TeamTier.MEDIUM, ClubSize.MEDIUM);
        sizeByTier.put(TeamTier.WEAK, ClubSize.SMALL);
        return sizeByTier;
    }

    private static Map<ClubSize, Integer> defaultOpeningMarginPercentBySize() {
        Map<ClubSize, Integer> marginBySize = new LinkedHashMap<>();
        marginBySize.put(ClubSize.SMALL, 10);
        marginBySize.put(ClubSize.MEDIUM, 25);
        marginBySize.put(ClubSize.LARGE, 50);
        return marginBySize;
    }

    private static List<Map<ClubSize, Double>> defaultSizeMultiplierBySeriesRank() {
        Map<ClubSize, Double> firstSeries = sizeMultiplierOf(0.75, 1.0, 1.6);
        Map<ClubSize, Double> secondSeries = sizeMultiplierOf(0.95, 1.0, 1.1);
        Map<ClubSize, Double> thirdSeries = sizeMultiplierOf(0.9, 1.0, 1.6);
        return List.of(firstSeries, secondSeries, thirdSeries);
    }

    private static Map<ClubSize, Double> sizeMultiplierOf(double small, double medium, double large) {
        Map<ClubSize, Double> multiplierBySize = new LinkedHashMap<>();
        multiplierBySize.put(ClubSize.SMALL, small);
        multiplierBySize.put(ClubSize.MEDIUM, medium);
        multiplierBySize.put(ClubSize.LARGE, large);
        return multiplierBySize;
    }

    private static RevenueProfile defaultRevenue() {
        List<Integer> baseGateBySeriesRank = List.of(520, 241, 90);
        int positionMaxPercent = 15;
        double streakPercentPerWin = 2.5;
        int streakMaxPercent = 10;
        int rivalryPercent = 20;
        int totalCapPercent = 40;
        int rivalryRounds = 6;
        int rivalryZoneExtraPositions = 2;
        int rivalryPointsGap = 3;
        return new RevenueProfile(baseGateBySeriesRank, positionMaxPercent, streakPercentPerWin, streakMaxPercent,
                rivalryPercent, totalCapPercent, rivalryRounds, rivalryZoneExtraPositions, rivalryPointsGap);
    }

    private static RenewalPolicyProfile defaultRenewal() {
        int startersConsidered = 14;
        int maximumAge = 33;
        int replacementSalaryEstimateThousands = 100;
        return new RenewalPolicyProfile(startersConsidered, maximumAge, replacementSalaryEstimateThousands);
    }
}
