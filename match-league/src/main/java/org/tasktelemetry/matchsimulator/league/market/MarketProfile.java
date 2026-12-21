package org.tasktelemetry.matchsimulator.league.market;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.league.market.computer.ComputerMarketProfile;
import org.tasktelemetry.matchsimulator.league.market.lot.MarketLotProfile;
import org.tasktelemetry.matchsimulator.league.roster.RosterLimitsProfile;

public record MarketProfile(
        PriceProfile price,
        MarketSizeProfile size,
        ComputerMarketProfile computer,
        RosterLimitsProfile roster,
        MarketLotProfile lot) {

    public MarketProfile {
        Objects.requireNonNull(price, "price profile must not be null");
        Objects.requireNonNull(size, "market size profile must not be null");
        Objects.requireNonNull(computer, "computer market profile must not be null");
        Objects.requireNonNull(roster, "roster limits profile must not be null");
        Objects.requireNonNull(lot, "market lot profile must not be null");
        requireSizesIncreasing(size, lot);
    }

    public static MarketProfile defaults() {
        PriceProfile price = defaultPrice();
        MarketSizeProfile size = defaultSize();
        ComputerMarketProfile computer = defaultComputer();
        RosterLimitsProfile roster = defaultRoster();
        MarketLotProfile lot = MarketLotProfile.defaults();
        return new MarketProfile(price, size, computer, roster, lot);
    }

    private static void requireSizesIncreasing(MarketSizeProfile size, MarketLotProfile lot) {
        int seasonStart = size.seasonStartPlayersPerSeries();
        int opening = size.openingFreeAgentsPerSeries();
        if (seasonStart <= lot.playersPerSeries()) {
            throw new IllegalArgumentException("season start players per series " + seasonStart
                    + " must exceed lot players per series " + lot.playersPerSeries());
        }
        if (opening <= seasonStart) {
            throw new IllegalArgumentException("opening free agents per series " + opening
                    + " must exceed season start players per series " + seasonStart);
        }
    }

    private static PriceProfile defaultPrice() {
        double priceMultiplier = 4.0;
        int freeAgentPercent = 50;
        int userMinimumPercent = 30;
        int userMaximumPercent = 100;
        int userStepPercent = 10;
        int bargainBelowPercent = 70;
        int minimumPriceThousands = 1;
        List<Integer> priceBandUpperBoundsThousands = List.of(600, 1600, 3200);
        return new PriceProfile(priceMultiplier, freeAgentPercent, userMinimumPercent, userMaximumPercent,
                userStepPercent, bargainBelowPercent, minimumPriceThousands, priceBandUpperBoundsThousands);
    }

    private static MarketSizeProfile defaultSize() {
        int openingFreeAgentsPerSeries = 100;
        int seasonStartPlayersPerSeries = 30;
        int talentPercent = 20;
        int talentMinimumGrowth = 70;
        int exitsPerSeason = 150;
        int unsoldSeasonsBeforeExit = 2;
        int minimumAge = 18;
        int maximumAge = 33;
        return new MarketSizeProfile(openingFreeAgentsPerSeries, seasonStartPlayersPerSeries, talentPercent,
                talentMinimumGrowth, exitsPerSeason, unsoldSeasonsBeforeExit, minimumAge, maximumAge);
    }

    private static ComputerMarketProfile defaultComputer() {
        int turnEveryRounds = 3;
        int reservePercentOfPayroll = 20;
        int maximumListingsPerClub = 1;
        Map<Role, Integer> startersByRole = roleValues(1, 4, 4, 2);
        List<Integer> replacementSalaryThousandsBySeries = List.of(150, 100, 70);
        return new ComputerMarketProfile(turnEveryRounds, reservePercentOfPayroll, maximumListingsPerClub,
                startersByRole, replacementSalaryThousandsBySeries);
    }

    private static RosterLimitsProfile defaultRoster() {
        int minimumPlayers = 18;
        int maximumPlayers = 25;
        Map<Role, Integer> minimumByRole = roleValues(2, 5, 5, 3);
        Map<Role, Integer> targetByRole = roleValues(2, 8, 7, 4);
        return new RosterLimitsProfile(minimumPlayers, maximumPlayers, minimumByRole, targetByRole);
    }

    private static Map<Role, Integer> roleValues(int goalkeepers, int defenders, int midfielders, int forwards) {
        Map<Role, Integer> valueByRole = new LinkedHashMap<>();
        valueByRole.put(Role.GOALKEEPER, goalkeepers);
        valueByRole.put(Role.DEFENDER, defenders);
        valueByRole.put(Role.MIDFIELDER, midfielders);
        valueByRole.put(Role.FORWARD, forwards);
        return valueByRole;
    }
}
