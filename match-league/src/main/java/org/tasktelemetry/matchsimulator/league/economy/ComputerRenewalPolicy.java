package org.tasktelemetry.matchsimulator.league.economy;

import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.league.leaders.PodiumSelector;
import org.tasktelemetry.matchsimulator.league.leaders.SeasonPodiums;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.rating.PlayerKey;

public final class ComputerRenewalPolicy {

    private final RenewalPolicyProfile policy;
    private final ClubFinanceProfile clubs;
    private final PlayerValuer valuer;
    private final PreferredTermRule termRule;
    private final RenewalDemandCalculator demandCalculator;
    private final PodiumSelector podiumSelector;

    private ComputerRenewalPolicy(EconomyProfile profile, PlayerValuer valuer, PreferredTermRule termRule,
            RenewalDemandCalculator demandCalculator, PodiumSelector podiumSelector) {
        this.policy = profile.renewal();
        this.clubs = profile.clubs();
        this.valuer = valuer;
        this.termRule = termRule;
        this.demandCalculator = demandCalculator;
        this.podiumSelector = podiumSelector;
    }

    public static ComputerRenewalPolicy of(EconomyProfile profile, PlayerValuer valuer, PreferredTermRule termRule,
            RenewalDemandCalculator demandCalculator, PodiumSelector podiumSelector) {
        Objects.requireNonNull(profile, "economy profile must not be null");
        Objects.requireNonNull(valuer, "player valuer must not be null");
        Objects.requireNonNull(termRule, "preferred term rule must not be null");
        Objects.requireNonNull(demandCalculator, "demand calculator must not be null");
        Objects.requireNonNull(podiumSelector, "podium selector must not be null");
        return new ComputerRenewalPolicy(profile, valuer, termRule, demandCalculator, podiumSelector);
    }

    public LeagueEconomy renew(LeagueEconomy economy, Season finished, String teamName, int nextSeriesRank,
            Set<String> retiredNames) {
        Objects.requireNonNull(economy, "economy must not be null");
        Objects.requireNonNull(finished, "finished season must not be null");
        Objects.requireNonNull(teamName, "team name must not be null");
        Objects.requireNonNull(retiredNames, "retired names must not be null");
        if (!isRenewedByTheComputer(economy, finished, teamName)) {
            return economy;
        }
        List<Player> roster = finished.league().teamNamed(teamName).squad().players();
        SpendingLimit limit = spendingLimitOf(economy, roster, teamName, nextSeriesRank, retiredNames);
        List<Player> candidates = candidatesOf(economy.contracts(), roster, teamName, retiredNames);
        SeasonPodiums podiums = podiumsOf(finished);
        return renewWithinLimit(economy, candidates, podiums, teamName, limit);
    }

    private boolean isRenewedByTheComputer(LeagueEconomy economy, Season finished, String teamName) {
        boolean isUserTeam = teamName.equals(finished.league().userTeamName());
        return economy.isOpen() && !isUserTeam;
    }

    private SpendingLimit spendingLimitOf(LeagueEconomy economy, List<Player> roster, String teamName,
            int nextSeriesRank, Set<String> retiredNames) {
        ClubAccount account = economy.account(teamName);
        int seriesIncome = clubs.seriesIncomeOf(nextSeriesRank, account.size());
        int available = account.balanceThousands() + seriesIncome;
        int committed = committedThousandsOf(economy.contracts(), roster, teamName, retiredNames);
        return new SpendingLimit(available, committed, policy.replacementSalaryEstimateThousands());
    }

    private int committedThousandsOf(ContractBook contracts, List<Player> roster, String teamName,
            Set<String> retiredNames) {
        return roster.stream()
                .mapToInt(player -> committedThousandsBy(contracts, teamName, player, retiredNames))
                .sum();
    }

    private int committedThousandsBy(ContractBook contracts, String teamName, Player player,
            Set<String> retiredNames) {
        if (retiredNames.contains(player.name())) {
            return policy.replacementSalaryEstimateThousands();
        }
        PlayerContract contract = contractOf(contracts, teamName, player);
        if (isOpenForRenewal(contract)) {
            return policy.replacementSalaryEstimateThousands();
        }
        return contract.renewal()
                .map(AgreedRenewal::salaryThousands)
                .orElse(contract.salaryThousands());
    }

    private List<Player> candidatesOf(ContractBook contracts, List<Player> roster, String teamName,
            Set<String> retiredNames) {
        Comparator<Player> byValue = Comparator.comparingInt(valuer::valueOf);
        Comparator<Player> mostValuableFirst = byValue.reversed().thenComparing(Player::name);
        return roster.stream()
                .filter(player -> !retiredNames.contains(player.name()))
                .sorted(mostValuableFirst)
                .limit(policy.startersConsidered())
                .filter(player -> player.age() <= policy.maximumAge())
                .filter(player -> hasContractOpenForRenewal(contracts, teamName, player))
                .toList();
    }

    private SeasonPodiums podiumsOf(Season finished) {
        return podiumSelector.select(finished.league(), finished.tallies(), finished.closedRoundCount());
    }

    private LeagueEconomy renewWithinLimit(LeagueEconomy economy, List<Player> candidates, SeasonPodiums podiums,
            String teamName, SpendingLimit limit) {
        ContractBook book = economy.contracts();
        SpendingLimit remaining = limit;
        for (Player candidate : candidates) {
            PlayerContract contract = contractOf(book, teamName, candidate);
            int years = termRule.yearsFor(candidate);
            ContractDemand demand = demandCalculator.demandFor(candidate, contract, years, podiums, teamName);
            int request = demand.requestThousands();
            if (!remaining.admits(request)) {
                continue;
            }
            PlayerKey key = new PlayerKey(teamName, candidate.name());
            AgreedRenewal renewal = new AgreedRenewal(request, demand.years());
            book = book.withRenewal(key, renewal);
            remaining = remaining.afterRenewalAt(request);
        }
        return economy.withContracts(book);
    }

    private boolean hasContractOpenForRenewal(ContractBook contracts, String teamName, Player player) {
        PlayerContract contract = contractOf(contracts, teamName, player);
        return isOpenForRenewal(contract);
    }

    private boolean isOpenForRenewal(PlayerContract contract) {
        return contract.isExpiring() && !contract.hasRenewal();
    }

    private PlayerContract contractOf(ContractBook contracts, String teamName, Player player) {
        PlayerKey key = new PlayerKey(teamName, player.name());
        return contracts.contractOf(key)
                .orElseThrow(() -> new IllegalStateException("the open economy has no contract for " + key));
    }

    private record SpendingLimit(int availableThousands, int committedThousands, int replacementEstimateThousands) {

        boolean admits(int requestThousands) {
            return availableThousands - committedWith(requestThousands) >= 0;
        }

        SpendingLimit afterRenewalAt(int requestThousands) {
            int committed = committedWith(requestThousands);
            return new SpendingLimit(availableThousands, committed, replacementEstimateThousands);
        }

        private int committedWith(int requestThousands) {
            return committedThousands - replacementEstimateThousands + requestThousands;
        }
    }
}
