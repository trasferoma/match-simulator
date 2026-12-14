package org.tasktelemetry.matchsimulator.league.transition;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import org.tasktelemetry.matchsimulator.dugout.StarScale;
import org.tasktelemetry.matchsimulator.league.economy.ComputerRenewalPolicy;
import org.tasktelemetry.matchsimulator.league.economy.EconomyProfile;
import org.tasktelemetry.matchsimulator.league.economy.InitialContractGenerator;
import org.tasktelemetry.matchsimulator.league.economy.LeagueEconomy;
import org.tasktelemetry.matchsimulator.league.economy.NextSeasonEconomyBuilder;
import org.tasktelemetry.matchsimulator.league.economy.PlayerValuer;
import org.tasktelemetry.matchsimulator.league.economy.PreferredTermRule;
import org.tasktelemetry.matchsimulator.league.economy.RenewalDemandCalculator;
import org.tasktelemetry.matchsimulator.league.evolution.RosterEvolution;
import org.tasktelemetry.matchsimulator.league.generation.LeagueProfile;
import org.tasktelemetry.matchsimulator.league.leaders.PodiumSelector;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.presentation.StarScaleDeriver;
import org.tasktelemetry.matchsimulator.league.rating.PlayerKey;

public final class SeasonEconomyTransition {

    private final ComputerRenewalPolicy renewalPolicy;
    private final NextSeasonEconomyBuilder economyBuilder;

    public SeasonEconomyTransition(ComputerRenewalPolicy renewalPolicy, NextSeasonEconomyBuilder economyBuilder) {
        this.renewalPolicy = Objects.requireNonNull(renewalPolicy, "renewal policy must not be null");
        this.economyBuilder = Objects.requireNonNull(economyBuilder, "economy builder must not be null");
    }

    public static SeasonEconomyTransition standard() {
        EconomyProfile profile = EconomyProfile.defaults();
        StarScaleDeriver scaleDeriver = StarScaleDeriver.standard();
        LeagueProfile leagueProfile = LeagueProfile.defaults();
        StarScale scale = scaleDeriver.derive(leagueProfile);
        PlayerValuer valuer = PlayerValuer.of(profile.value(), scale);
        PreferredTermRule termRule = PreferredTermRule.of(profile.term(), valuer);
        RenewalDemandCalculator demandCalculator = RenewalDemandCalculator.of(profile.demand(), valuer);
        PodiumSelector podiumSelector = PodiumSelector.standard();
        ComputerRenewalPolicy renewalPolicy = ComputerRenewalPolicy.of(profile, valuer, termRule, demandCalculator,
                podiumSelector);
        InitialContractGenerator contractGenerator = InitialContractGenerator.of(profile, valuer, termRule);
        NextSeasonEconomyBuilder economyBuilder = NextSeasonEconomyBuilder.of(profile, contractGenerator);
        return new SeasonEconomyTransition(renewalPolicy, economyBuilder);
    }

    LeagueEconomy renewedByTheComputer(LeagueEconomy economy, Season finished, String teamName,
            int nextSeriesRank, Set<String> retiredNames) {
        return renewalPolicy.renew(economy, finished, teamName, nextSeriesRank, retiredNames);
    }

    Set<String> releasedNamesOf(LeagueEconomy economy, String teamName, Set<String> retiredNames) {
        List<PlayerKey> expiring = economy.contracts().expiringWithoutRenewal(teamName);
        Set<String> releasedNames = new LinkedHashSet<>();
        for (PlayerKey key : expiring) {
            if (!retiredNames.contains(key.playerName())) {
                releasedNames.add(key.playerName());
            }
        }
        return releasedNames;
    }

    LeagueEconomy economyOfTheNextSeason(Season finished, LeagueEconomy economyWithRenewals,
            Map<String, RosterEvolution> rosters, Map<String, Integer> nextSeriesRankByTeam, long seed) {
        return economyBuilder.build(finished, economyWithRenewals, rosters, nextSeriesRankByTeam, seed);
    }
}
