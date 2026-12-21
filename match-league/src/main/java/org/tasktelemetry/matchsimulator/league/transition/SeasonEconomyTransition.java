package org.tasktelemetry.matchsimulator.league.transition;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.dugout.StarRater;
import org.tasktelemetry.matchsimulator.dugout.StarScale;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.league.academy.AcademyIntakeSelector;
import org.tasktelemetry.matchsimulator.league.academy.AcademyIntakes;
import org.tasktelemetry.matchsimulator.league.academy.AcademyProfile;
import org.tasktelemetry.matchsimulator.league.economy.ComputerRenewalPolicy;
import org.tasktelemetry.matchsimulator.league.economy.EconomyProfile;
import org.tasktelemetry.matchsimulator.league.economy.InitialContractGenerator;
import org.tasktelemetry.matchsimulator.league.economy.LeagueEconomy;
import org.tasktelemetry.matchsimulator.league.economy.NextSeasonEconomyBuilder;
import org.tasktelemetry.matchsimulator.league.economy.PlayerValuer;
import org.tasktelemetry.matchsimulator.league.economy.PreferredTermRule;
import org.tasktelemetry.matchsimulator.league.economy.RenewalDemandCalculator;
import org.tasktelemetry.matchsimulator.league.evolution.EvolutionProfile;
import org.tasktelemetry.matchsimulator.league.evolution.PlayerEvolver;
import org.tasktelemetry.matchsimulator.league.evolution.RetirementRule;
import org.tasktelemetry.matchsimulator.league.evolution.RosterEvolution;
import org.tasktelemetry.matchsimulator.league.generation.LeagueProfile;
import org.tasktelemetry.matchsimulator.league.generation.ReplacementPlayerGenerator;
import org.tasktelemetry.matchsimulator.league.leaders.PodiumSelector;
import org.tasktelemetry.matchsimulator.league.market.MarketChange;
import org.tasktelemetry.matchsimulator.league.market.MarketPlayerGenerator;
import org.tasktelemetry.matchsimulator.league.market.MarketProfile;
import org.tasktelemetry.matchsimulator.league.market.MarketSeasonUpdater;
import org.tasktelemetry.matchsimulator.league.market.MarketSeasonUpdater.MarketUpdate;
import org.tasktelemetry.matchsimulator.league.market.MarketSeasonUpdater.ReleasedPlayer;
import org.tasktelemetry.matchsimulator.league.market.TransferExecutor;
import org.tasktelemetry.matchsimulator.league.market.TransferMarket;
import org.tasktelemetry.matchsimulator.league.market.TransferPriceRule;
import org.tasktelemetry.matchsimulator.league.market.computer.ComputerMarketRound;
import org.tasktelemetry.matchsimulator.league.market.computer.ComputerTransferPolicy;
import org.tasktelemetry.matchsimulator.league.market.computer.MarketTurnSchedule;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;
import org.tasktelemetry.matchsimulator.league.model.PlayerId;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.presentation.StarScaleDeriver;
import org.tasktelemetry.matchsimulator.league.rating.RatingLedger;
import org.tasktelemetry.matchsimulator.league.roster.RosterLimitRule;
import org.tasktelemetry.matchsimulator.league.roster.RosterMinimumFiller;

public final class SeasonEconomyTransition {

    private final ComputerRenewalPolicy renewalPolicy;
    private final NextSeasonEconomyBuilder economyBuilder;
    private final MarketSeasonUpdater marketUpdater;
    private final ComputerMarketRound openingRound;
    private final RosterMinimumFiller minimumFiller;
    private final AcademyIntakeSelector academySelector;
    private final int academyContractYears;

    public SeasonEconomyTransition(ComputerRenewalPolicy renewalPolicy, NextSeasonEconomyBuilder economyBuilder,
            MarketSeasonUpdater marketUpdater, ComputerMarketRound openingRound,
            RosterMinimumFiller minimumFiller) {
        this(renewalPolicy, economyBuilder, marketUpdater, openingRound, minimumFiller,
                standardAcademySelector(), standardAcademyContractYears());
    }

    public SeasonEconomyTransition(ComputerRenewalPolicy renewalPolicy, NextSeasonEconomyBuilder economyBuilder,
            MarketSeasonUpdater marketUpdater, ComputerMarketRound openingRound,
            RosterMinimumFiller minimumFiller, AcademyIntakeSelector academySelector, int academyContractYears) {
        this.renewalPolicy = Objects.requireNonNull(renewalPolicy, "renewal policy must not be null");
        this.economyBuilder = Objects.requireNonNull(economyBuilder, "economy builder must not be null");
        this.marketUpdater = Objects.requireNonNull(marketUpdater, "market updater must not be null");
        this.openingRound = Objects.requireNonNull(openingRound, "opening round must not be null");
        this.minimumFiller = Objects.requireNonNull(minimumFiller, "minimum filler must not be null");
        this.academySelector = Objects.requireNonNull(academySelector, "academy selector must not be null");
        this.academyContractYears = academyContractYears;
    }

    public static SeasonEconomyTransition standard() {
        AcademyProfile academyProfile = AcademyProfile.defaults();
        return standard(academyProfile);
    }

    public static SeasonEconomyTransition standard(AcademyProfile academyProfile) {
        MarketProfile marketProfile = MarketProfile.defaults();
        return standard(academyProfile, marketProfile);
    }

    public static SeasonEconomyTransition standard(MarketProfile marketProfile) {
        AcademyProfile academyProfile = AcademyProfile.defaults();
        return standard(academyProfile, marketProfile);
    }

    private static SeasonEconomyTransition standard(AcademyProfile academyProfile, MarketProfile marketProfile) {
        Objects.requireNonNull(academyProfile, "academy profile must not be null");
        Objects.requireNonNull(marketProfile, "market profile must not be null");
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
        TransferPriceRule priceRule = TransferPriceRule.of(marketProfile.price(), valuer);
        TransferExecutor executor = TransferExecutor.of(profile, demandCalculator, priceRule);
        RosterLimitRule rosterRule = RosterLimitRule.of(marketProfile.roster());
        StarRater starRater = new StarRater(scale);
        ComputerTransferPolicy policy = ComputerTransferPolicy.of(marketProfile, valuer, priceRule, rosterRule,
                starRater, executor);
        MarketTurnSchedule schedule = MarketTurnSchedule.of(marketProfile.computer());
        ComputerMarketRound openingRound = ComputerMarketRound.of(schedule, policy, executor, rosterRule);
        MarketPlayerGenerator playerGenerator = MarketPlayerGenerator.of(marketProfile.size(), leagueProfile,
                contractGenerator);
        MarketSeasonUpdater marketUpdater = standardMarketUpdater(marketProfile, playerGenerator);
        ReplacementPlayerGenerator youngsterGenerator = ReplacementPlayerGenerator.standard();
        RosterMinimumFiller minimumFiller = RosterMinimumFiller.of(marketProfile.roster(), youngsterGenerator);
        AcademyIntakeSelector academySelector = AcademyIntakeSelector.standard(academyProfile);
        return new SeasonEconomyTransition(renewalPolicy, economyBuilder, marketUpdater, openingRound,
                minimumFiller, academySelector, academyProfile.contractYears());
    }

    private static AcademyIntakeSelector standardAcademySelector() {
        return AcademyIntakeSelector.standard();
    }

    private static int standardAcademyContractYears() {
        return AcademyProfile.defaults().contractYears();
    }

    private static MarketSeasonUpdater standardMarketUpdater(MarketProfile marketProfile,
            MarketPlayerGenerator playerGenerator) {
        EvolutionProfile evolutionProfile = EvolutionProfile.defaults();
        PlayerEvolver playerEvolver = new PlayerEvolver(evolutionProfile);
        RetirementRule retirementRule = new RetirementRule(evolutionProfile);
        int minimumTeamMinutes = evolutionProfile.results().minimumSeasonMinutes();
        return MarketSeasonUpdater.of(marketProfile.size(), playerEvolver, retirementRule, playerGenerator,
                minimumTeamMinutes);
    }

    LeagueEconomy renewedByTheComputer(LeagueEconomy economy, Season finished, String teamName,
            int nextSeriesRank, Set<String> retiredNames) {
        return renewalPolicy.renew(economy, finished, teamName, nextSeriesRank, retiredNames);
    }

    Set<String> releasedNamesOf(LeagueEconomy economy, LeagueTeam team, Set<String> retiredNames) {
        List<PlayerId> expiring = economy.contracts().expiringWithoutRenewal(team.playerIds());
        Set<String> releasedNames = new LinkedHashSet<>();
        for (PlayerId id : expiring) {
            String playerName = nameOf(team, id);
            if (!retiredNames.contains(playerName)) {
                releasedNames.add(playerName);
            }
        }
        return releasedNames;
    }

    private String nameOf(LeagueTeam team, PlayerId id) {
        Player player = team.playerOf(id).orElseThrow();
        return player.name();
    }

    LeagueEconomy economyOfTheNextSeason(Season finished, LeagueEconomy economyWithRenewals, League next,
            Map<String, RosterEvolution> rosters, Map<String, Integer> nextSeriesRankByTeam, long seed) {
        return economyBuilder.build(finished, economyWithRenewals, next, rosters, nextSeriesRankByTeam, seed);
    }

    LeagueEconomy economyBeforeTheSalaries(Season finished, LeagueEconomy economyWithRenewals, League next,
            Map<String, RosterEvolution> rosters, Map<String, Integer> nextSeriesRankByTeam, long seed) {
        return economyBuilder.buildBeforeSalaries(finished, economyWithRenewals, next, rosters,
                nextSeriesRankByTeam, seed);
    }

    LeagueEconomy economyAfterTheSalaries(LeagueEconomy economy, League league) {
        return economyBuilder.paySalaries(economy, league);
    }

    LeagueEconomy economyWithContractsOfTheNewcomers(LeagueEconomy economy, League league, String teamName,
            List<Player> newcomers, long seed) {
        return economyBuilder.withContractsOfTheNewcomers(economy, league, teamName, newcomers, seed);
    }

    AcademyIntakes academyIntakesFor(League league, Collection<String> takenNames, long seed) {
        return academySelector.intakesOf(league, takenNames, seed);
    }

    LeagueEconomy economyWithContractsOfTheAcademy(LeagueEconomy economy, League league, String teamName,
            List<Player> newcomers) {
        return economyBuilder.withEntryContractsOfTheNewcomers(economy, league, teamName, newcomers,
                academyContractYears);
    }

    MarketUpdate updatedMarket(TransferMarket market, List<ReleasedPlayer> released, RatingLedger finishedRatings,
            League next, long seed) {
        return marketUpdater.update(market, released, finishedRatings, next, seed);
    }

    MarketChange openingRoundOf(Season season) {
        return openingRound.seasonOpening(season);
    }

    List<Player> youngstersFor(Squad squad, Collection<String> takenNames, long seed) {
        return minimumFiller.fill(squad, takenNames, seed);
    }
}
