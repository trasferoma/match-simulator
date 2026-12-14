package org.tasktelemetry.matchsimulator.calibration.league;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.dugout.StarScale;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.league.economy.ClubAccount;
import org.tasktelemetry.matchsimulator.league.economy.ClubFinanceProfile;
import org.tasktelemetry.matchsimulator.league.economy.ContractBook;
import org.tasktelemetry.matchsimulator.league.economy.EconomyProfile;
import org.tasktelemetry.matchsimulator.league.economy.LeagueEconomy;
import org.tasktelemetry.matchsimulator.league.economy.PlayerContract;
import org.tasktelemetry.matchsimulator.league.economy.PlayerValuer;
import org.tasktelemetry.matchsimulator.league.generation.LeagueProfile;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.presentation.StarScaleDeriver;
import org.tasktelemetry.matchsimulator.league.rating.PlayerKey;

public final class EconomySeasonMeasurer {

    private static final int FIRST_SEASON = 1;
    private static final int NO_SERIES_INCOME = 0;

    private final ClubFinanceProfile clubs;
    private final PlayerValuer valuer;

    public EconomySeasonMeasurer(ClubFinanceProfile clubs, PlayerValuer valuer) {
        this.clubs = Objects.requireNonNull(clubs, "club finance profile must not be null");
        this.valuer = Objects.requireNonNull(valuer, "player valuer must not be null");
    }

    public static EconomySeasonMeasurer standard() {
        EconomyProfile profile = EconomyProfile.defaults();
        StarScaleDeriver scaleDeriver = StarScaleDeriver.standard();
        LeagueProfile leagueProfile = LeagueProfile.defaults();
        StarScale scale = scaleDeriver.derive(leagueProfile);
        PlayerValuer valuer = PlayerValuer.of(profile.value(), scale);
        return new EconomySeasonMeasurer(profile.clubs(), valuer);
    }

    public Map<String, Integer> openingBalancesOf(Season season) {
        Map<String, Integer> balances = new LinkedHashMap<>();
        LeagueEconomy economy = season.economy();
        League league = season.league();
        List<LeagueTeam> teams = teamsOf(league);
        for (LeagueTeam team : teams) {
            String teamName = team.name();
            ClubAccount account = economy.account(teamName);
            balances.put(teamName, account.balanceThousands());
        }
        return balances;
    }

    public List<ClubSeasonFigures> measure(long seed, Season finished, Map<String, Integer> openingBalances,
            Season next) {
        League league = finished.league();
        Map<String, Integer> seriesRanks = seriesRanksOf(league);
        SeasonContext context = new SeasonContext(seed, finished, next, seriesRanks, openingBalances);
        List<LeagueTeam> teams = teamsOf(league);
        List<ClubSeasonFigures> figures = new ArrayList<>();
        for (LeagueTeam team : teams) {
            ClubSeasonFigures teamFigures = figuresOf(context, team);
            figures.add(teamFigures);
        }
        return figures;
    }

    private ClubSeasonFigures figuresOf(SeasonContext context, LeagueTeam team) {
        String teamName = team.name();
        Season finished = context.finished();
        ClubGroup group = groupOf(context, teamName);
        int openingBalance = openingBalanceOf(context, teamName);
        int closingBalance = closingBalanceOf(finished, teamName);
        int seriesIncome = seriesIncomeOf(finished, group);
        int payroll = payrollOf(finished, teamName);
        List<Player> players = team.squad().players();
        int expiringCount = expiringCountOf(finished, teamName, players);
        ClubTurnover turnover = turnoverOf(context, team);
        return new ClubSeasonFigures(context.seed(), finished.seasonNumber(), teamName, group, openingBalance,
                closingBalance, seriesIncome, payroll, players.size(), expiringCount, turnover);
    }

    private ClubGroup groupOf(SeasonContext context, String teamName) {
        Map<String, Integer> seriesRanks = context.seriesRanks();
        int seriesRank = seriesRanks.get(teamName);
        LeagueEconomy economy = context.finished().economy();
        ClubAccount account = economy.account(teamName);
        return new ClubGroup(seriesRank, account.size());
    }

    private int openingBalanceOf(SeasonContext context, String teamName) {
        Map<String, Integer> openingBalances = context.openingBalances();
        return openingBalances.get(teamName);
    }

    private int closingBalanceOf(Season finished, String teamName) {
        LeagueEconomy economy = finished.economy();
        ClubAccount account = economy.account(teamName);
        return account.balanceThousands();
    }

    private int payrollOf(Season finished, String teamName) {
        LeagueEconomy economy = finished.economy();
        ContractBook contracts = economy.contracts();
        return contracts.payrollOf(teamName);
    }

    private int seriesIncomeOf(Season season, ClubGroup group) {
        if (season.seasonNumber() == FIRST_SEASON) {
            return NO_SERIES_INCOME;
        }
        return clubs.seriesIncomeOf(group.seriesRank(), group.size());
    }

    private int expiringCountOf(Season finished, String teamName, List<Player> players) {
        LeagueEconomy economy = finished.economy();
        ContractBook contracts = economy.contracts();
        return (int) players.stream()
                .filter(player -> isExpiring(contracts, teamName, player))
                .count();
    }

    private boolean isExpiring(ContractBook contracts, String teamName, Player player) {
        PlayerContract contract = contractOf(contracts, teamName, player);
        return contract.isExpiring();
    }

    private ClubTurnover turnoverOf(SeasonContext context, LeagueTeam team) {
        String teamName = team.name();
        List<Player> before = team.squad().players();
        League nextLeague = context.next().league();
        LeagueTeam nextTeam = nextLeague.teamNamed(teamName);
        List<Player> after = nextTeam.squad().players();
        List<Swap> swaps = swapsOf(before, after);
        ContractBook previousContracts = context.finished().economy().contracts();
        ContractBook nextContracts = context.next().economy().contracts();
        int expiredLeavers = countExpiredLeavers(swaps, previousContracts, teamName);
        int otherLeavers = swaps.size() - expiredLeavers;
        List<Replacement> replacements = replacementsOf(teamName, swaps, previousContracts, nextContracts);
        return new ClubTurnover(expiredLeavers, otherLeavers, replacements);
    }

    private int countExpiredLeavers(List<Swap> swaps, ContractBook previousContracts, String teamName) {
        long expiredLeavers = swaps.stream()
                .filter(swap -> isExpiring(previousContracts, teamName, swap.leaver()))
                .count();
        return (int) expiredLeavers;
    }

    private List<Swap> swapsOf(List<Player> before, List<Player> after) {
        if (before.size() != after.size()) {
            throw new IllegalStateException("the roster size changed from " + before.size() + " to " + after.size());
        }
        List<Swap> swaps = new ArrayList<>();
        for (int position = 0; position < before.size(); position++) {
            Player leaver = before.get(position);
            Player successor = after.get(position);
            if (!leaver.name().equals(successor.name())) {
                Swap swap = new Swap(leaver, successor);
                swaps.add(swap);
            }
        }
        return swaps;
    }

    private List<Replacement> replacementsOf(String teamName, List<Swap> swaps, ContractBook previousContracts,
            ContractBook nextContracts) {
        List<Replacement> replacements = new ArrayList<>();
        for (Swap swap : swaps) {
            Player leaver = swap.leaver();
            Player successor = swap.successor();
            PlayerContract leaverContract = contractOf(previousContracts, teamName, leaver);
            PlayerContract successorContract = contractOf(nextContracts, teamName, successor);
            double leaverLevel = valuer.levelFractionOf(leaver);
            double successorLevel = valuer.levelFractionOf(successor);
            Replacement replacement = new Replacement(leaverContract.salaryThousands(),
                    successorContract.salaryThousands(), leaverLevel, successorLevel);
            replacements.add(replacement);
        }
        return replacements;
    }

    private PlayerContract contractOf(ContractBook contracts, String teamName, Player player) {
        PlayerKey key = new PlayerKey(teamName, player.name());
        return contracts.contractOf(key)
                .orElseThrow(() -> new IllegalStateException("the economy has no contract for " + key));
    }

    private Map<String, Integer> seriesRanksOf(League league) {
        List<String> divisions = league.groups().stream()
                .map(LeagueGroup::division)
                .distinct()
                .toList();
        Map<String, Integer> seriesRanks = new LinkedHashMap<>();
        for (LeagueGroup group : league.groups()) {
            int seriesRank = divisions.indexOf(group.division()) + 1;
            for (LeagueTeam team : group.teams()) {
                seriesRanks.put(team.name(), seriesRank);
            }
        }
        return seriesRanks;
    }

    private List<LeagueTeam> teamsOf(League league) {
        return league.groups().stream()
                .map(LeagueGroup::teams)
                .flatMap(List::stream)
                .toList();
    }

    private record Swap(Player leaver, Player successor) {
    }

    private record SeasonContext(long seed, Season finished, Season next, Map<String, Integer> seriesRanks,
            Map<String, Integer> openingBalances) {
    }
}
