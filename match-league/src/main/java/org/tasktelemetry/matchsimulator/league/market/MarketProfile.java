package org.tasktelemetry.matchsimulator.league.market;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.league.market.computer.ComputerMarketProfile;
import org.tasktelemetry.matchsimulator.league.roster.RosterLimitsProfile;

public record MarketProfile(
        PriceProfile price,
        MarketSizeProfile size,
        ComputerMarketProfile computer,
        RosterLimitsProfile roster) {

    public MarketProfile {
        Objects.requireNonNull(price, "price profile must not be null");
        Objects.requireNonNull(size, "market size profile must not be null");
        Objects.requireNonNull(computer, "computer market profile must not be null");
        Objects.requireNonNull(roster, "roster limits profile must not be null");
    }

    public static MarketProfile defaults() {
        PriceProfile price = defaultPrice();
        MarketSizeProfile size = defaultSize();
        ComputerMarketProfile computer = defaultComputer();
        RosterLimitsProfile roster = defaultRoster();
        return new MarketProfile(price, size, computer, roster);
    }

    private static PriceProfile defaultPrice() {
        double priceMultiplier = 1.0;
        int freeAgentPercent = 50;
        int userMinimumPercent = 30;
        int userMaximumPercent = 100;
        int userStepPercent = 10;
        int bargainBelowPercent = 70;
        int minimumPriceThousands = 1;
        List<Integer> priceBandUpperBoundsThousands = List.of(250, 1000, 3000);
        return new PriceProfile(priceMultiplier, freeAgentPercent, userMinimumPercent, userMaximumPercent,
                userStepPercent, bargainBelowPercent, minimumPriceThousands, priceBandUpperBoundsThousands);
    }

    private static MarketSizeProfile defaultSize() {
        int openingFreeAgentsPerSeries = 40;
        int newPlayersPerSeries = 15;
        int talentPercent = 20;
        int talentMinimumGrowth = 70;
        int exitsPerSeason = 45;
        int unsoldSeasonsBeforeExit = 2;
        int minimumAge = 18;
        int maximumAge = 33;
        return new MarketSizeProfile(openingFreeAgentsPerSeries, newPlayersPerSeries, talentPercent,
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
