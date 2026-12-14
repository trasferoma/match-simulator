package org.tasktelemetry.matchsimulator.league.economy;

import java.util.List;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.league.leaders.PodiumSelector;
import org.tasktelemetry.matchsimulator.league.leaders.SeasonPodiums;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.rating.PlayerKey;

public final class ContractDesk {

    private final RenewalDemandCalculator demandCalculator;
    private final PreferredTermRule termRule;
    private final PodiumSelector podiumSelector;

    private ContractDesk(RenewalDemandCalculator demandCalculator, PreferredTermRule termRule,
            PodiumSelector podiumSelector) {
        this.demandCalculator = demandCalculator;
        this.termRule = termRule;
        this.podiumSelector = podiumSelector;
    }

    public static ContractDesk of(RenewalDemandCalculator demandCalculator, PreferredTermRule termRule,
            PodiumSelector podiumSelector) {
        Objects.requireNonNull(demandCalculator, "demand calculator must not be null");
        Objects.requireNonNull(termRule, "preferred term rule must not be null");
        Objects.requireNonNull(podiumSelector, "podium selector must not be null");
        return new ContractDesk(demandCalculator, termRule, podiumSelector);
    }

    public RenewalOutcome renew(Season season, int playerIndex) {
        Objects.requireNonNull(season, "season must not be null");
        if (!hasUserEconomy(season)) {
            return RenewalOutcome.NO_ECONOMY;
        }
        if (season.isOver()) {
            return RenewalOutcome.SEASON_OVER;
        }
        String teamName = season.league().userTeamName();
        Player player = userPlayerAt(season, teamName, playerIndex);
        PlayerKey key = new PlayerKey(teamName, player.name());
        PlayerContract contract = contractOf(season, key);
        if (!contract.isExpiring()) {
            return RenewalOutcome.NOT_EXPIRING;
        }
        if (contract.hasRenewal()) {
            return RenewalOutcome.ALREADY_RENEWED;
        }
        AgreedRenewal renewal = agreedRenewalOf(season, teamName, player, contract);
        recordRenewal(season, key, renewal);
        return RenewalOutcome.SIGNED;
    }

    private boolean hasUserEconomy(Season season) {
        boolean economyIsOpen = season.economy().isOpen();
        boolean hasUserTeam = season.league().userTeam().isPresent();
        return economyIsOpen && hasUserTeam;
    }

    private Player userPlayerAt(Season season, String teamName, int playerIndex) {
        List<Player> roster = season.league().teamNamed(teamName).squad().players();
        boolean indexInRoster = playerIndex >= 0 && playerIndex < roster.size();
        if (!indexInRoster) {
            throw new IllegalArgumentException("player index must be between 0 and " + (roster.size() - 1)
                    + ", was " + playerIndex);
        }
        return roster.get(playerIndex);
    }

    private PlayerContract contractOf(Season season, PlayerKey key) {
        return season.economy().contracts().contractOf(key)
                .orElseThrow(() -> new IllegalStateException("the open economy has no contract for " + key));
    }

    private AgreedRenewal agreedRenewalOf(Season season, String teamName, Player player, PlayerContract contract) {
        int years = termRule.yearsFor(player);
        SeasonPodiums podiums = podiumsOf(season);
        ContractDemand demand = demandCalculator.demandFor(player, contract, years, podiums, teamName);
        return new AgreedRenewal(demand.requestThousands(), demand.years());
    }

    private SeasonPodiums podiumsOf(Season season) {
        return podiumSelector.select(season.league(), season.tallies(), season.closedRoundCount());
    }

    private void recordRenewal(Season season, PlayerKey key, AgreedRenewal renewal) {
        LeagueEconomy economy = season.economy();
        ContractBook renewed = economy.contracts().withRenewal(key, renewal);
        LeagueEconomy updated = economy.withContracts(renewed);
        season.recordEconomy(updated);
    }
}
