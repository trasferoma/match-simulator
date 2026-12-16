package org.tasktelemetry.matchsimulator.calibration.league;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;

import org.tasktelemetry.matchsimulator.dugout.StarScale;
import org.tasktelemetry.matchsimulator.league.economy.ClubAccount;
import org.tasktelemetry.matchsimulator.league.economy.ClubFinanceProfile;
import org.tasktelemetry.matchsimulator.league.economy.ContractBook;
import org.tasktelemetry.matchsimulator.league.economy.EconomyProfile;
import org.tasktelemetry.matchsimulator.league.economy.PlayerContract;
import org.tasktelemetry.matchsimulator.league.economy.PlayerValuer;
import org.tasktelemetry.matchsimulator.league.economy.PreferredTermRule;
import org.tasktelemetry.matchsimulator.league.economy.RenewalDemandCalculator;
import org.tasktelemetry.matchsimulator.league.generation.LeagueProfile;
import org.tasktelemetry.matchsimulator.league.market.MarketProfile;
import org.tasktelemetry.matchsimulator.league.market.SaleListing;
import org.tasktelemetry.matchsimulator.league.market.Transfer;
import org.tasktelemetry.matchsimulator.league.market.TransferExecutor;
import org.tasktelemetry.matchsimulator.league.market.TransferMarket;
import org.tasktelemetry.matchsimulator.league.market.TransferPriceRule;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;
import org.tasktelemetry.matchsimulator.league.model.PlayerId;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.presentation.StarScaleDeriver;
import org.tasktelemetry.matchsimulator.league.standings.Standings;
import org.tasktelemetry.matchsimulator.league.standings.StandingsCalculator;
import org.tasktelemetry.matchsimulator.league.standings.StandingsRow;
import org.tasktelemetry.matchsimulator.league.transition.MovementKind;
import org.tasktelemetry.matchsimulator.league.transition.MovementPlanner;
import org.tasktelemetry.matchsimulator.league.transition.SeasonMovements;
import org.tasktelemetry.matchsimulator.league.transition.TeamMovement;

public final class MarketSeasonMeasurer {

    private static final int FIRST_SEASON = 1;
    private static final int NO_SERIES_INCOME = 0;

    private final ClubFinanceProfile clubs;
    private final PlayerValuer valuer;
    private final MarketProfile marketProfile;
    private final MovementPlanner movementPlanner;
    private final StandingsCalculator standingsCalculator;
    private final TransferExecutor executor;

    public MarketSeasonMeasurer(ClubFinanceProfile clubs, PlayerValuer valuer, MarketProfile marketProfile,
            MovementPlanner movementPlanner, StandingsCalculator standingsCalculator,
            TransferExecutor executor) {
        this.clubs = Objects.requireNonNull(clubs, "club finance profile must not be null");
        this.valuer = Objects.requireNonNull(valuer, "player valuer must not be null");
        this.marketProfile = Objects.requireNonNull(marketProfile, "market profile must not be null");
        this.movementPlanner = Objects.requireNonNull(movementPlanner, "movement planner must not be null");
        this.standingsCalculator = Objects.requireNonNull(standingsCalculator,
                "standings calculator must not be null");
        this.executor = Objects.requireNonNull(executor, "transfer executor must not be null");
    }

    public static MarketSeasonMeasurer standard() {
        EconomyProfile profile = EconomyProfile.defaults();
        StarScaleDeriver scaleDeriver = StarScaleDeriver.standard();
        LeagueProfile leagueProfile = LeagueProfile.defaults();
        StarScale scale = scaleDeriver.derive(leagueProfile);
        PlayerValuer valuer = PlayerValuer.of(profile.value(), scale);
        MarketProfile marketProfile = MarketProfile.defaults();
        MovementPlanner movementPlanner = new MovementPlanner();
        StandingsCalculator standingsCalculator = new StandingsCalculator();
        TransferExecutor executor = standardExecutor(profile, marketProfile, valuer);
        return new MarketSeasonMeasurer(profile.clubs(), valuer, marketProfile, movementPlanner,
                standingsCalculator, executor);
    }

    private static TransferExecutor standardExecutor(EconomyProfile profile, MarketProfile marketProfile,
            PlayerValuer valuer) {
        PreferredTermRule termRule = PreferredTermRule.of(profile.term(), valuer);
        RenewalDemandCalculator demandCalculator = RenewalDemandCalculator.of(profile.demand(), valuer);
        TransferPriceRule priceRule = TransferPriceRule.of(marketProfile.price(), valuer);
        return TransferExecutor.of(profile, termRule, demandCalculator, priceRule);
    }

    public SeasonObserver startObserving(Season season) {
        return SeasonObserver.start(season, marketProfile, executor);
    }

    public MarketSeasonFigures measure(long seed, Season finished, SeasonObservation observed, Season next,
            Set<String> promoted) {
        League league = finished.league();
        Map<String, Integer> seriesRanks = seriesRanksOf(league);
        SeasonMovements movements = planMovements(finished);
        Map<String, Integer> positions = positionsOf(finished);
        SeasonContext context = new SeasonContext(seed, finished, next, observed, seriesRanks, movements,
                positions, promoted);
        List<ClubMarketRow> rows = rowsOf(context);
        MarketFlow flow = flowOf(context);
        return new MarketSeasonFigures(seed, finished.seasonNumber(), rows, flow);
    }

    private List<ClubMarketRow> rowsOf(SeasonContext context) {
        League league = context.finished().league();
        List<ClubMarketRow> rows = new ArrayList<>();
        for (LeagueTeam team : teamsOf(league)) {
            ClubMarketRow row = rowOf(context, team);
            rows.add(row);
        }
        return rows;
    }

    private ClubMarketRow rowOf(SeasonContext context, LeagueTeam team) {
        String teamName = team.name();
        ClubGroup group = groupOf(context, teamName);
        MovementKind movementKind = movementKindOf(context, teamName);
        int finalPosition = finalPositionOf(context, teamName);
        ClubSeasonFigures accounts = accountsOf(context, team, group);
        double meanLevel = meanLevelOf(team);
        ClubRosterFigures roster = rosterFiguresOf(context, teamName);
        int substitutes = substitutesOf(context, team);
        boolean promotedIntoSeason = isPromotedIntoSeason(context, teamName);
        return new ClubMarketRow(context.seed(), context.finished().seasonNumber(), teamName, group,
                promotedIntoSeason, movementKind, finalPosition, accounts, meanLevel, roster,
                substitutes);
    }

    private SeasonMovements planMovements(Season finished) {
        return movementPlanner.plan(finished);
    }

    private int finalPositionOf(SeasonContext context, String teamName) {
        return context.positions().get(teamName);
    }

    private ClubRosterFigures rosterFiguresOf(SeasonContext context, String teamName) {
        return context.observed().rosters().get(teamName);
    }

    private boolean isPromotedIntoSeason(SeasonContext context, String teamName) {
        return context.promoted().contains(teamName);
    }

    private ClubGroup groupOf(SeasonContext context, String teamName) {
        int seriesRank = context.seriesRanks().get(teamName);
        ClubAccount account = context.finished().economy().account(teamName);
        return new ClubGroup(seriesRank, account.size());
    }

    private MovementKind movementKindOf(SeasonContext context, String teamName) {
        SeasonMovements movements = context.movements();
        return movements.movementOf(teamName)
                .map(TeamMovement::kind)
                .orElse(MovementKind.STAYED);
    }

    private Map<String, Integer> positionsOf(Season finished) {
        Map<String, Integer> positions = new LinkedHashMap<>();
        for (LeagueGroup group : finished.league().groups()) {
            Standings standings = standingsCalculator.calculate(finished, group);
            for (StandingsRow row : standings.rows()) {
                positions.put(row.teamName(), row.position());
            }
        }
        return positions;
    }

    private ClubSeasonFigures accountsOf(SeasonContext context, LeagueTeam team, ClubGroup group) {
        String teamName = team.name();
        Season finished = context.finished();
        SeasonObservation observed = context.observed();
        int recordedOpening = recordedOpeningBalanceOf(observed, teamName);
        int marketNet = marketNetOf(observed.transfers(), teamName);
        int openingBalance = recordedOpening + marketNet;
        int closingBalance = closingBalanceOf(finished, teamName);
        int seriesIncome = seriesIncomeOf(finished, group);
        int payroll = payrollOf(finished, team);
        int expiringCount = expiringCountOf(finished, team);
        int contractCount = contractCountOf(team);
        ClubTurnover noTurnover = ClubTurnover.none();
        return new ClubSeasonFigures(context.seed(), finished.seasonNumber(), teamName, group, openingBalance,
                closingBalance, seriesIncome, payroll, contractCount, expiringCount, noTurnover);
    }

    private int recordedOpeningBalanceOf(SeasonObservation observed, String teamName) {
        return observed.openingBalances().get(teamName);
    }

    private int contractCountOf(LeagueTeam team) {
        return team.squad().players().size();
    }

    private int marketNetOf(List<ChargedTransfer> transfers, String teamName) {
        int received = transfers.stream()
                .filter(charged -> isSoldBy(charged.transfer(), teamName))
                .mapToInt(ChargedTransfer::priceThousands)
                .sum();
        int paid = transfers.stream()
                .filter(charged -> charged.transfer().buyerTeam().equals(teamName))
                .mapToInt(ChargedTransfer::buyerCostThousands)
                .sum();
        return received - paid;
    }

    private boolean isSoldBy(Transfer transfer, String teamName) {
        return transfer.sellerTeam().filter(teamName::equals).isPresent();
    }

    private int closingBalanceOf(Season finished, String teamName) {
        ClubAccount account = finished.economy().account(teamName);
        return account.balanceThousands();
    }

    private int seriesIncomeOf(Season season, ClubGroup group) {
        if (season.seasonNumber() == FIRST_SEASON) {
            return NO_SERIES_INCOME;
        }
        return clubs.seriesIncomeOf(group.seriesRank(), group.size());
    }

    private int payrollOf(Season finished, LeagueTeam team) {
        ContractBook contracts = finished.economy().contracts();
        return contracts.payrollOf(team.playerIds());
    }

    private int expiringCountOf(Season finished, LeagueTeam team) {
        ContractBook contracts = finished.economy().contracts();
        return (int) team.playerIds().stream()
                .filter(id -> isExpiring(contracts, id))
                .count();
    }

    private boolean isExpiring(ContractBook contracts, PlayerId id) {
        PlayerContract contract = contracts.contractOf(id)
                .orElseThrow(() -> new IllegalStateException("the economy has no contract for " + id));
        return contract.isExpiring();
    }

    private double meanLevelOf(LeagueTeam team) {
        return team.squad().players().stream()
                .mapToDouble(valuer::levelFractionOf)
                .average()
                .orElseThrow();
    }

    private int substitutesOf(SeasonContext context, LeagueTeam team) {
        LeagueTeam nextTeam = context.next().league().teamNamed(team.name());
        Set<PlayerId> nextIds = new TreeSet<>(nextTeam.playerIds());
        Set<PlayerId> previousIds = new TreeSet<>(team.playerIds());
        List<Transfer> openingTransfers = context.next().market().lastTransfers();
        Set<PlayerId> boughtIds = PlayerIdSetUtility.ofTransfers(openingTransfers);
        Set<PlayerId> arrived = PlayerIdSetUtility.difference(nextIds, previousIds);
        Set<PlayerId> youngsters = PlayerIdSetUtility.difference(arrived, boughtIds);
        return youngsters.size();
    }

    private MarketFlow flowOf(SeasonContext context) {
        TransferMarket endMarket = context.finished().market();
        if (!endMarket.isOpen()) {
            return MarketFlow.closed();
        }
        TransferMarket nextMarket = context.next().market();
        List<Transfer> openingTransfers = nextMarket.lastTransfers();
        Set<PlayerId> endIds = PlayerIdSetUtility.ofAll(endMarket);
        Set<PlayerId> nextIds = PlayerIdSetUtility.ofAll(nextMarket);
        Set<PlayerId> boughtIds = PlayerIdSetUtility.ofTransfers(openingTransfers);
        Set<PlayerId> afterTheUpdate = PlayerIdSetUtility.union(nextIds, boughtIds);
        Set<PlayerId> gone = PlayerIdSetUtility.difference(endIds, afterTheUpdate);
        Arrivals arrivals = arrivalsOf(context, endIds, afterTheUpdate);
        SeasonObservation observed = context.observed();
        List<Transfer> inSeasonTransfers = observed.inSeasonTransfers();
        int endFreeAgents = endMarket.freeAgents().size();
        int endListings = endMarket.listings().size();
        int nextFreeAgents = nextMarket.freeAgents().size();
        int nextListings = nextMarket.listings().size();
        int nextStartSize = nextFreeAgents + nextListings;
        List<Integer> listingAges = endMarket.listings().stream()
                .map(SaleListing::listedRounds)
                .toList();
        return new MarketFlow(true, observed.startFreeAgents(), observed.startListings(), endFreeAgents,
                endListings, arrivals.generated(), arrivals.released(), arrivals.newListings(), gone.size(),
                nextStartSize, inSeasonTransfers, openingTransfers, listingAges);
    }

    private Arrivals arrivalsOf(SeasonContext context, Set<PlayerId> endIds, Set<PlayerId> afterTheUpdate) {
        Set<PlayerId> entered = PlayerIdSetUtility.difference(afterTheUpdate, endIds);
        Set<PlayerId> nextListed = PlayerIdSetUtility.ofListings(context.next().market());
        Set<PlayerId> listedAtOpening = PlayerIdSetUtility.intersection(entered, nextListed);
        Set<PlayerId> freeAgents = PlayerIdSetUtility.difference(entered, listedAtOpening);
        Set<PlayerId> rostered = rosteredIdsOf(context.finished().league());
        Set<PlayerId> released = PlayerIdSetUtility.intersection(freeAgents, rostered);
        int generated = freeAgents.size() - released.size();
        int newListings = context.observed().newListings() + listedAtOpening.size();
        return new Arrivals(generated, released.size(), newListings);
    }

    private Set<PlayerId> rosteredIdsOf(League league) {
        Set<PlayerId> rostered = new TreeSet<>();
        for (LeagueTeam team : teamsOf(league)) {
            rostered.addAll(team.playerIds());
        }
        return rostered;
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

    private record Arrivals(int generated, int released, int newListings) {
    }

    private record SeasonContext(long seed, Season finished, Season next, SeasonObservation observed,
            Map<String, Integer> seriesRanks, SeasonMovements movements, Map<String, Integer> positions,
            Set<String> promoted) {
    }
}
