package org.tasktelemetry.matchsimulator.league.transition;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.league.calendar.CalendarBuilder;
import org.tasktelemetry.matchsimulator.dugout.StarScale;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.league.academy.AcademyIntakes;
import org.tasktelemetry.matchsimulator.league.economy.ContractBook;
import org.tasktelemetry.matchsimulator.league.economy.EconomyProfile;
import org.tasktelemetry.matchsimulator.league.economy.LeagueEconomy;
import org.tasktelemetry.matchsimulator.league.economy.PlayerContract;
import org.tasktelemetry.matchsimulator.league.economy.PlayerValuer;
import org.tasktelemetry.matchsimulator.league.economy.clubsize.ClubSizeReview;
import org.tasktelemetry.matchsimulator.league.economy.clubsize.ClubSizeRule;
import org.tasktelemetry.matchsimulator.league.economy.negotiation.AttachmentBook;
import org.tasktelemetry.matchsimulator.league.economy.negotiation.AttachmentMeter;
import org.tasktelemetry.matchsimulator.league.economy.negotiation.NegotiationProfile;
import org.tasktelemetry.matchsimulator.league.economy.negotiation.SeasonNegotiations;
import org.tasktelemetry.matchsimulator.league.evolution.EvolutionProfile;
import org.tasktelemetry.matchsimulator.league.evolution.PlayerEvolver;
import org.tasktelemetry.matchsimulator.league.evolution.RetirementRule;
import org.tasktelemetry.matchsimulator.league.evolution.RosterEvolution;
import org.tasktelemetry.matchsimulator.league.evolution.RosterEvolver;
import org.tasktelemetry.matchsimulator.league.evolution.SeasonEvolution;
import org.tasktelemetry.matchsimulator.league.generation.LeagueProfile;
import org.tasktelemetry.matchsimulator.league.generation.ReplacementPlayerGenerator;
import org.tasktelemetry.matchsimulator.league.history.SeasonHistory;
import org.tasktelemetry.matchsimulator.league.history.SeasonRecord;
import org.tasktelemetry.matchsimulator.league.management.ManagementApproval;
import org.tasktelemetry.matchsimulator.league.management.ExpectedPositionRanker;
import org.tasktelemetry.matchsimulator.league.management.ExpectedPositions;
import org.tasktelemetry.matchsimulator.league.management.ManagementProfile;
import org.tasktelemetry.matchsimulator.league.market.MarketChange;
import org.tasktelemetry.matchsimulator.league.market.MarketProfile;
import org.tasktelemetry.matchsimulator.league.market.MarketSeasonUpdater.MarketUpdate;
import org.tasktelemetry.matchsimulator.league.market.MarketSeasonUpdater.ReleasedPlayer;
import org.tasktelemetry.matchsimulator.league.market.Transfer;
import org.tasktelemetry.matchsimulator.league.market.TransferMarket;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;
import org.tasktelemetry.matchsimulator.league.model.PlayerId;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.model.SeasonCalendar;
import org.tasktelemetry.matchsimulator.league.presentation.StarScaleDeriver;
import org.tasktelemetry.matchsimulator.league.rating.RatingLedger;
import org.tasktelemetry.matchsimulator.league.records.CareerProgress;
import org.tasktelemetry.matchsimulator.league.seed.SeedMixer;
import org.tasktelemetry.matchsimulator.league.standings.StandingsCalculator;

public final class NextSeasonStarter {

    private static final String NEXT_SEASON_STREAM = "next season";
    private static final String CALENDAR_STREAM = "calendar";
    private static final String ACADEMY_STREAM = "academy";
    private static final String MINIMUM_FILL_STREAM = "roster minimum";
    private static final List<Transfer> NO_TRANSFERS = List.of();
    private static final List<Player> NO_PLAYERS = List.of();
    private static final AcademyIntakes NO_INTAKES = AcademyIntakes.none();

    private final ManagementProfile managementProfile = ManagementProfile.defaults();
    private final MovementPlanner movementPlanner;
    private final CalendarBuilder calendarBuilder;
    private final RosterEvolver rosterEvolver;
    private final SeasonArchiver seasonArchiver;
    private final SeasonEconomyTransition economyTransition;
    private final AttachmentMeter attachmentMeter;
    private final ClubSizeReviewer clubSizeReviewer;
    private final ExpectedPositionRanker positionRanker = ExpectedPositionRanker.standard();

    public NextSeasonStarter(
            MovementPlanner movementPlanner, CalendarBuilder calendarBuilder, RosterEvolver rosterEvolver) {
        this(movementPlanner, calendarBuilder, rosterEvolver, SeasonArchiver.standard());
    }

    public NextSeasonStarter(MovementPlanner movementPlanner, CalendarBuilder calendarBuilder,
            RosterEvolver rosterEvolver, SeasonArchiver seasonArchiver) {
        this(movementPlanner, calendarBuilder, rosterEvolver, seasonArchiver, SeasonEconomyTransition.standard());
    }

    public NextSeasonStarter(MovementPlanner movementPlanner, CalendarBuilder calendarBuilder,
            RosterEvolver rosterEvolver, SeasonArchiver seasonArchiver, SeasonEconomyTransition economyTransition) {
        this(movementPlanner, calendarBuilder, rosterEvolver, seasonArchiver, economyTransition,
                standardAttachmentMeter());
    }

    public NextSeasonStarter(MovementPlanner movementPlanner, CalendarBuilder calendarBuilder,
            RosterEvolver rosterEvolver, SeasonArchiver seasonArchiver, SeasonEconomyTransition economyTransition,
            AttachmentMeter attachmentMeter) {
        this(movementPlanner, calendarBuilder, rosterEvolver, seasonArchiver, economyTransition, attachmentMeter,
                ClubSizeReviewer.standard());
    }

    private NextSeasonStarter(MovementPlanner movementPlanner, CalendarBuilder calendarBuilder,
            RosterEvolver rosterEvolver, SeasonArchiver seasonArchiver, SeasonEconomyTransition economyTransition,
            AttachmentMeter attachmentMeter, ClubSizeReviewer clubSizeReviewer) {
        this.movementPlanner = Objects.requireNonNull(movementPlanner, "movement planner must not be null");
        this.calendarBuilder = Objects.requireNonNull(calendarBuilder, "calendar builder must not be null");
        this.rosterEvolver = Objects.requireNonNull(rosterEvolver, "roster evolver must not be null");
        this.seasonArchiver = Objects.requireNonNull(seasonArchiver, "season archiver must not be null");
        this.economyTransition = Objects.requireNonNull(economyTransition, "economy transition must not be null");
        this.attachmentMeter = Objects.requireNonNull(attachmentMeter, "attachment meter must not be null");
        this.clubSizeReviewer = Objects.requireNonNull(clubSizeReviewer, "club size reviewer must not be null");
    }

    public static NextSeasonStarter standard() {
        MovementPlanner movementPlanner = new MovementPlanner();
        CalendarBuilder calendarBuilder = new CalendarBuilder();
        RosterEvolver rosterEvolver = standardRosterEvolver();
        return new NextSeasonStarter(movementPlanner, calendarBuilder, rosterEvolver);
    }

    public static NextSeasonStarter standard(MarketProfile marketProfile) {
        SeasonEconomyTransition economyTransition = SeasonEconomyTransition.standard(marketProfile);
        AttachmentMeter attachmentMeter = standardAttachmentMeter();
        return standard(economyTransition, attachmentMeter);
    }

    public static NextSeasonStarter standard(AttachmentMeter attachmentMeter) {
        SeasonEconomyTransition economyTransition = SeasonEconomyTransition.standard();
        return standard(economyTransition, attachmentMeter);
    }

    private static NextSeasonStarter standard(SeasonEconomyTransition economyTransition,
            AttachmentMeter attachmentMeter) {
        MovementPlanner movementPlanner = new MovementPlanner();
        CalendarBuilder calendarBuilder = new CalendarBuilder();
        RosterEvolver rosterEvolver = standardRosterEvolver();
        SeasonArchiver seasonArchiver = SeasonArchiver.standard();
        return new NextSeasonStarter(movementPlanner, calendarBuilder, rosterEvolver, seasonArchiver,
                economyTransition, attachmentMeter);
    }

    private static AttachmentMeter standardAttachmentMeter() {
        EconomyProfile economyProfile = EconomyProfile.defaults();
        NegotiationProfile negotiationProfile = NegotiationProfile.defaults();
        StarScaleDeriver scaleDeriver = StarScaleDeriver.standard();
        LeagueProfile leagueProfile = LeagueProfile.defaults();
        StarScale scale = scaleDeriver.derive(leagueProfile);
        PlayerValuer valuer = PlayerValuer.of(economyProfile.value(), scale);
        return AttachmentMeter.of(negotiationProfile.attachment(), valuer);
    }

    private static RosterEvolver standardRosterEvolver() {
        EvolutionProfile profile = EvolutionProfile.defaults();
        PlayerEvolver playerEvolver = new PlayerEvolver(profile);
        RetirementRule retirementRule = new RetirementRule(profile);
        ReplacementPlayerGenerator replacementGenerator = ReplacementPlayerGenerator.standard();
        return new RosterEvolver(playerEvolver, retirementRule, replacementGenerator, profile);
    }

    public NextSeasonStarter withClubSizeRule(ClubSizeRule rule) {
        Objects.requireNonNull(rule, "club size rule must not be null");
        MovementProfile movementProfile = MovementProfile.defaults();
        StandingsCalculator standingsCalculator = new StandingsCalculator();
        ClubSizeReviewer reviewer = ClubSizeReviewer.of(rule, movementProfile, standingsCalculator);
        return new NextSeasonStarter(movementPlanner, calendarBuilder, rosterEvolver, seasonArchiver,
                economyTransition, attachmentMeter, reviewer);
    }

    public Season startNextSeason(Season finished) {
        SeasonEvolution evolution = startNextSeasonWithEvolution(finished);
        return evolution.season();
    }

    public SeasonEvolution startNextSeasonWithEvolution(Season finished) {
        Objects.requireNonNull(finished, "finished season must not be null");
        if (finished.market().isOpen()) {
            return startNextSeasonWithTheMarket(finished);
        }
        League previous = finished.league();
        NewGroupsPlan plan = movementPlanner.planGroups(finished);
        long seed = deriveSeed(previous.seed());
        Map<String, Integer> nextSeriesRankByTeam = nextSeriesRankByTeam(previous, plan);
        ReviewedEconomy reviewed = reviewClubSizes(finished);
        EvolvedRosters evolved = evolveRosters(finished, reviewed.economy(), nextSeriesRankByTeam, seed,
                rosterEvolver::evolve);
        Map<String, RosterEvolution> rosters = evolved.rosters();
        League next = composeLeague(previous, plan, rosters, seed);
        Season season = startedSeasonOf(next, finished);
        recordEconomyOfTheNextSeason(season, finished, evolved, nextSeriesRankByTeam, seed);
        recordAttachmentsOfTheNextSeason(season, finished);
        recordExpectedPositionsOfTheNextSeason(season);
        return evolutionOf(season, previous, rosters, reviewed.review());
    }

    private SeasonEvolution startNextSeasonWithTheMarket(Season finished) {
        League previous = finished.league();
        NewGroupsPlan plan = movementPlanner.planGroups(finished);
        long seed = deriveSeed(previous.seed());
        Map<String, Integer> nextSeriesRankByTeam = nextSeriesRankByTeam(previous, plan);
        ReviewedEconomy reviewed = reviewClubSizes(finished);
        EvolvedRosters evolved = evolveRosters(finished, reviewed.economy(), nextSeriesRankByTeam, seed,
                rosterEvolver::evolveWithoutReplacement);
        Map<String, RosterEvolution> rosters = evolved.rosters();
        League evolvedLeague = composeLeague(previous, plan, rosters, seed);
        MarketUpdate marketUpdate = updateMarket(finished, evolved, evolvedLeague, seed);
        League next = evolvedLeague.withNextPlayerId(marketUpdate.nextPlayerId());
        Season season = startedSeasonOf(next, finished);
        recordEconomyBeforeTheSalaries(season, finished, evolved, nextSeriesRankByTeam, seed);
        recordMarketOfTheNextSeason(season, marketUpdate);
        List<Transfer> openingTransfers = playTheOpeningRound(season);
        AcademyIntakes academyIntakes = addYoungstersFromTheAcademy(season, seed);
        Map<String, List<Player>> youngstersByTeam = addYoungstersWhereBelowTheMinimum(season, seed);
        paySalariesOfTheNextSeason(season);
        recordAttachmentsOfTheNextSeason(season, finished);
        recordExpectedPositionsOfTheNextSeason(season);
        return evolutionAfterTheMarket(season, previous, rosters, openingTransfers, academyIntakes,
                youngstersByTeam, reviewed.review());
    }

    private ReviewedEconomy reviewClubSizes(Season finished) {
        LeagueEconomy economy = finished.economy();
        SeasonMovements movements = movementPlanner.plan(finished);
        ClubSizeReview review = clubSizeReviewer.review(finished, economy, movements);
        LeagueEconomy resized = clubSizeReviewer.resized(economy, review);
        return new ReviewedEconomy(review, resized);
    }

    private void recordExpectedPositionsOfTheNextSeason(Season season) {
        ExpectedPositions expectedPositions = positionRanker.expectedPositionsOf(season.league());
        season.recordExpectedPositions(expectedPositions);
    }

    private League composeLeague(League previous, NewGroupsPlan plan, Map<String, RosterEvolution> rosters,
            long seed) {
        PlayerIdIssuer idIssuer = new PlayerIdIssuer(previous.nextPlayerId());
        List<LeagueGroup> groups = composeGroups(previous, plan, rosters, seed, idIssuer);
        int nextPlayerId = idIssuer.nextValue();
        return new League(seed, groups, previous.userTeamName(), nextPlayerId);
    }

    private Season startedSeasonOf(League next, Season finished) {
        int nextSeasonNumber = finished.seasonNumber() + 1;
        ManagementApproval carriedApproval = finished.managementApproval().carriedToNextSeason(managementProfile);
        SeasonHistory history = historyWithTheFinishedSeason(finished);
        Season season = Season.started(next, nextSeasonNumber, carriedApproval, history);
        CareerProgress careerProgress = finished.careerProgress().forNextSeason();
        season.recordCareerProgress(careerProgress);
        return season;
    }

    private MarketUpdate updateMarket(Season finished, EvolvedRosters evolved, League evolvedLeague, long seed) {
        List<ReleasedPlayer> released = releasedPlayersOf(finished.league(), evolved);
        return economyTransition.updatedMarket(finished.market(), released, finished.ratings(), evolvedLeague,
                seed);
    }

    private List<ReleasedPlayer> releasedPlayersOf(League previous, EvolvedRosters evolved) {
        ContractBook contracts = evolved.economyWithRenewals().contracts();
        List<ReleasedPlayer> released = new ArrayList<>();
        for (RosterEvolution roster : evolved.rosters().values()) {
            LeagueTeam previousTeam = previous.teamNamed(roster.teamName());
            for (Player player : roster.released()) {
                ReleasedPlayer releasedPlayer = releasedPlayerOf(player, previousTeam, contracts);
                released.add(releasedPlayer);
            }
        }
        return released;
    }

    private ReleasedPlayer releasedPlayerOf(Player player, LeagueTeam previousTeam, ContractBook contracts) {
        PlayerId id = previousTeam.idOf(player.name());
        PlayerContract lastContract = contracts.contractOf(id)
                .orElseThrow(() -> new IllegalStateException("the economy has no contract for " + id));
        int lastSalary = lastContract.salaryThousands();
        return new ReleasedPlayer(id, player, lastSalary, previousTeam.playerIds());
    }

    private void recordEconomyBeforeTheSalaries(Season season, Season finished, EvolvedRosters evolved,
            Map<String, Integer> nextSeriesRankByTeam, long seed) {
        LeagueEconomy economy = economyTransition.economyBeforeTheSalaries(finished, evolved.economyWithRenewals(),
                season.league(), evolved.rosters(), nextSeriesRankByTeam, seed);
        season.recordEconomy(economy);
    }

    private void recordMarketOfTheNextSeason(Season season, MarketUpdate marketUpdate) {
        TransferMarket market = marketUpdate.market();
        season.recordMarket(market);
    }

    private List<Transfer> playTheOpeningRound(Season season) {
        MarketChange opening = economyTransition.openingRoundOf(season);
        return opening.transfers();
    }

    private AcademyIntakes addYoungstersFromTheAcademy(Season season, long seed) {
        long academySeed = streamSeed(seed, ACADEMY_STREAM);
        Set<String> takenNames = namesInUse(season);
        AcademyIntakes intakes = economyTransition.academyIntakesFor(season.league(), takenNames, academySeed);
        recordYoungsters(season, intakes.playersByTeam(), economyTransition::economyWithContractsOfTheAcademy);
        return intakes;
    }

    private Map<String, List<Player>> addYoungstersWhereBelowTheMinimum(Season season, long seed) {
        long fillSeed = streamSeed(seed, MINIMUM_FILL_STREAM);
        Map<String, List<Player>> youngstersByTeam = chooseYoungsters(season, fillSeed);
        recordYoungsters(season, youngstersByTeam,
                (economy, league, teamName, youngsters) ->
                        economyTransition.economyWithContractsOfTheNewcomers(economy, league, teamName, youngsters,
                                seed));
        return youngstersByTeam;
    }

    private Map<String, List<Player>> chooseYoungsters(Season season, long fillSeed) {
        Set<String> takenNames = namesInUse(season);
        Map<String, List<Player>> youngstersByTeam = new LinkedHashMap<>();
        for (LeagueGroup group : season.league().groups()) {
            for (LeagueTeam team : group.teams()) {
                List<Player> youngsters = economyTransition.youngstersFor(team.squad(), takenNames, fillSeed);
                if (!youngsters.isEmpty()) {
                    youngstersByTeam.put(team.name(), youngsters);
                    youngsters.forEach(youngster -> takenNames.add(youngster.name()));
                }
            }
        }
        return youngstersByTeam;
    }

    private Set<String> namesInUse(Season season) {
        Set<String> names = new LinkedHashSet<>();
        for (LeagueGroup group : season.league().groups()) {
            for (LeagueTeam team : group.teams()) {
                team.squad().players().forEach(player -> names.add(player.name()));
            }
        }
        season.market().freeAgents().forEach(freeAgent -> names.add(freeAgent.player().name()));
        return names;
    }

    private void recordYoungsters(Season season, Map<String, List<Player>> youngstersByTeam,
            ContractsOfTheYoungsters contractsOfTheYoungsters) {
        if (youngstersByTeam.isEmpty()) {
            return;
        }
        League league = season.league();
        int youngsterCount = youngstersByTeam.values().stream()
                .mapToInt(List::size)
                .sum();
        int firstYoungsterId = league.nextPlayerId();
        int counterAfterTheYoungsters = firstYoungsterId + youngsterCount;
        PlayerIdIssuer idIssuer = new PlayerIdIssuer(firstYoungsterId);
        League countedLeague = league.withNextPlayerId(counterAfterTheYoungsters);
        League withYoungsters = leagueWithYoungsters(countedLeague, youngstersByTeam, idIssuer);
        LeagueEconomy economy = economyWithContractsOfTheYoungsters(season.economy(), withYoungsters,
                youngstersByTeam, contractsOfTheYoungsters);
        MarketChange change = new MarketChange(withYoungsters, economy, season.market(), season.negotiations(),
                season.missedRounds(), NO_TRANSFERS);
        season.recordMarketChange(change);
    }

    private League leagueWithYoungsters(League league, Map<String, List<Player>> youngstersByTeam,
            PlayerIdIssuer idIssuer) {
        League updated = league;
        for (Map.Entry<String, List<Player>> entry : youngstersByTeam.entrySet()) {
            LeagueTeam team = updated.teamNamed(entry.getKey());
            LeagueTeam withYoungsters = teamWithYoungsters(team, entry.getValue(), idIssuer);
            updated = updated.withTeam(withYoungsters);
        }
        return updated;
    }

    private LeagueTeam teamWithYoungsters(LeagueTeam team, List<Player> youngsters, PlayerIdIssuer idIssuer) {
        List<Player> players = new ArrayList<>(team.squad().players());
        List<PlayerId> ids = new ArrayList<>(team.playerIds());
        for (Player youngster : youngsters) {
            PlayerId id = idIssuer.issue();
            players.add(youngster);
            ids.add(id);
        }
        Squad squad = new Squad(team.name(), team.squad().coach(), players);
        return new LeagueTeam(squad, team.tier(), ids);
    }

    private LeagueEconomy economyWithContractsOfTheYoungsters(LeagueEconomy economy, League league,
            Map<String, List<Player>> youngstersByTeam, ContractsOfTheYoungsters contractsOfTheYoungsters) {
        LeagueEconomy updated = economy;
        for (Map.Entry<String, List<Player>> entry : youngstersByTeam.entrySet()) {
            updated = contractsOfTheYoungsters.add(updated, league, entry.getKey(), entry.getValue());
        }
        return updated;
    }

    @FunctionalInterface
    private interface ContractsOfTheYoungsters {

        LeagueEconomy add(LeagueEconomy economy, League league, String teamName, List<Player> youngsters);
    }

    private void paySalariesOfTheNextSeason(Season season) {
        LeagueEconomy paid = economyTransition.economyAfterTheSalaries(season.economy(), season.league());
        season.recordEconomy(paid);
    }

    private SeasonEvolution evolutionAfterTheMarket(Season season, League previous,
            Map<String, RosterEvolution> rosters, List<Transfer> openingTransfers, AcademyIntakes academyIntakes,
            Map<String, List<Player>> youngstersByTeam, ClubSizeReview clubSizeReview) {
        Optional<String> userTeamName = previous.userTeam();
        if (userTeamName.isEmpty()) {
            return new SeasonEvolution(season, null, NO_TRANSFERS, academyIntakes, clubSizeReview);
        }
        String userTeam = userTeamName.get();
        List<Transfer> userSales = salesBy(userTeam, openingTransfers);
        List<String> soldNames = userSales.stream()
                .map(Transfer::playerName)
                .toList();
        List<Player> userAcademyYoungsters = academyIntakes.playersOf(userTeam);
        List<Player> userFillYoungsters = youngstersByTeam.getOrDefault(userTeam, NO_PLAYERS);
        List<Player> userYoungsters = new ArrayList<>(userAcademyYoungsters);
        userYoungsters.addAll(userFillYoungsters);
        Squad finalSquad = season.league().teamNamed(userTeam).squad();
        RosterEvolution userRoster = rosters.get(userTeam).afterMarket(finalSquad, soldNames, userYoungsters);
        return new SeasonEvolution(season, userRoster, userSales, academyIntakes, clubSizeReview);
    }

    private List<Transfer> salesBy(String sellerTeam, List<Transfer> transfers) {
        return transfers.stream()
                .filter(transfer -> transfer.sellerTeam().filter(sellerTeam::equals).isPresent())
                .toList();
    }

    private void recordEconomyOfTheNextSeason(Season season, Season finished, EvolvedRosters evolved,
            Map<String, Integer> nextSeriesRankByTeam, long seed) {
        if (!finished.economy().isOpen()) {
            return;
        }
        LeagueEconomy economy = economyTransition.economyOfTheNextSeason(finished, evolved.economyWithRenewals(),
                season.league(), evolved.rosters(), nextSeriesRankByTeam, seed);
        season.recordEconomy(economy);
    }

    private void recordAttachmentsOfTheNextSeason(Season season, Season finished) {
        Optional<String> userTeamName = finished.league().userTeam();
        if (!finished.economy().isOpen() || userTeamName.isEmpty()) {
            return;
        }
        LeagueTeam nextUserTeam = season.league().teamNamed(userTeamName.get());
        ContractBook nextContracts = season.economy().contracts();
        int closedRounds = finished.closedRoundCount();
        AttachmentBook attachments = attachmentMeter.measure(finished.ratings(), finished.missedRounds(),
                closedRounds, nextUserTeam, nextContracts);
        SeasonNegotiations negotiations = SeasonNegotiations.none().withAttachments(attachments);
        season.recordNegotiations(negotiations);
    }

    private Map<String, Integer> nextSeriesRankByTeam(League previous, NewGroupsPlan plan) {
        List<String> divisions = previous.groups().stream()
                .map(LeagueGroup::division)
                .distinct()
                .toList();
        Map<String, Integer> seriesRankByTeam = new LinkedHashMap<>();
        for (PlannedGroup planned : plan.groups()) {
            int seriesRank = divisions.indexOf(planned.division()) + 1;
            for (PlannedTeam team : planned.teams()) {
                seriesRankByTeam.put(team.teamName(), seriesRank);
            }
        }
        return seriesRankByTeam;
    }

    private SeasonHistory historyWithTheFinishedSeason(Season finished) {
        SeasonRecord finishedRecord = seasonArchiver.archive(finished);
        return finished.history().with(finishedRecord);
    }

    private EvolvedRosters evolveRosters(Season finished, LeagueEconomy resizedEconomy,
            Map<String, Integer> nextSeriesRankByTeam, long seed, LeavingEvolution leavingEvolution) {
        RatingLedger ledger = finished.ratings();
        LeagueEconomy economy = resizedEconomy;
        Map<String, RosterEvolution> rosters = new LinkedHashMap<>();
        for (LeagueGroup group : finished.league().groups()) {
            for (LeagueTeam team : group.teams()) {
                String teamName = team.name();
                Set<String> retiredNames = rosterEvolver.retirementsOf(team.squad(), ledger, seed);
                int nextSeriesRank = nextSeriesRankByTeam.get(teamName);
                economy = economyTransition.renewedByTheComputer(economy, finished, teamName, nextSeriesRank,
                        retiredNames);
                Set<String> releasedNames = economyTransition.releasedNamesOf(economy, team, retiredNames);
                RosterEvolution roster = leavingEvolution.evolve(team, ledger, seed, retiredNames, releasedNames);
                rosters.put(teamName, roster);
            }
        }
        return new EvolvedRosters(rosters, economy);
    }

    @FunctionalInterface
    private interface LeavingEvolution {

        RosterEvolution evolve(LeagueTeam team, RatingLedger ledger, long seed, Set<String> retiredNames,
                Set<String> releasedNames);
    }

    private record ReviewedEconomy(ClubSizeReview review, LeagueEconomy economy) {
    }

    private record EvolvedRosters(Map<String, RosterEvolution> rosters, LeagueEconomy economyWithRenewals) {
    }

    private SeasonEvolution evolutionOf(Season season, League previous, Map<String, RosterEvolution> rosters,
            ClubSizeReview clubSizeReview) {
        Optional<String> userTeamName = previous.userTeam();
        if (userTeamName.isEmpty()) {
            return new SeasonEvolution(season, null, NO_TRANSFERS, NO_INTAKES, clubSizeReview);
        }
        String userTeam = userTeamName.get();
        RosterEvolution userRoster = rosters.get(userTeam);
        return new SeasonEvolution(season, userRoster, NO_TRANSFERS, NO_INTAKES, clubSizeReview);
    }

    private long deriveSeed(long previousSeed) {
        return streamSeed(previousSeed, NEXT_SEASON_STREAM);
    }

    private List<LeagueGroup> composeGroups(League previous, NewGroupsPlan plan,
            Map<String, RosterEvolution> rosters, long seed, PlayerIdIssuer idIssuer) {
        List<LeagueGroup> groups = new ArrayList<>();
        for (LeagueGroup previousGroup : previous.groups()) {
            PlannedGroup planned = plan.groupOf(previousGroup.division());
            LeagueGroup group = composeGroup(previous, previousGroup, planned, rosters, seed, idIssuer);
            groups.add(group);
        }
        return groups;
    }

    private LeagueGroup composeGroup(League previous, LeagueGroup previousGroup, PlannedGroup planned,
            Map<String, RosterEvolution> rosters, long seed, PlayerIdIssuer idIssuer) {
        List<LeagueTeam> teams = composeTeams(previous, planned, rosters, idIssuer);
        List<String> teamNames = planned.teams().stream()
                .map(PlannedTeam::teamName)
                .toList();
        SeasonCalendar calendar = buildCalendar(previousGroup, teamNames, seed);
        return new LeagueGroup(previousGroup.division(), previousGroup.index(), teams, calendar);
    }

    private List<LeagueTeam> composeTeams(League previous, PlannedGroup planned,
            Map<String, RosterEvolution> rosters, PlayerIdIssuer idIssuer) {
        List<LeagueTeam> teams = new ArrayList<>();
        for (PlannedTeam plannedTeam : planned.teams()) {
            String teamName = plannedTeam.teamName();
            RosterEvolution roster = rosters.get(teamName);
            LeagueTeam previousTeam = previous.teamNamed(teamName);
            List<PlayerId> playerIds = playerIdsOf(roster, previousTeam, idIssuer);
            LeagueTeam team = new LeagueTeam(roster.squad(), plannedTeam.tier(), playerIds);
            teams.add(team);
        }
        return teams;
    }

    private List<PlayerId> playerIdsOf(RosterEvolution roster, LeagueTeam previousTeam, PlayerIdIssuer idIssuer) {
        List<String> arrivedNames = roster.arrived().stream()
                .map(Player::name)
                .toList();
        List<PlayerId> playerIds = new ArrayList<>();
        for (Player player : roster.squad().players()) {
            PlayerId playerId = idOfPlayer(player, arrivedNames, previousTeam, idIssuer);
            playerIds.add(playerId);
        }
        return playerIds;
    }

    private PlayerId idOfPlayer(Player player, List<String> arrivedNames, LeagueTeam previousTeam,
            PlayerIdIssuer idIssuer) {
        if (arrivedNames.contains(player.name())) {
            return idIssuer.issue();
        }
        return previousTeam.idOf(player.name());
    }

    private SeasonCalendar buildCalendar(LeagueGroup group, List<String> teamNames, long seed) {
        String calendarStream = CALENDAR_STREAM + " " + group.groupId();
        long calendarSeed = streamSeed(seed, calendarStream);
        return calendarBuilder.build(teamNames, calendarSeed);
    }

    private static final class PlayerIdIssuer {

        private int nextValue;

        private PlayerIdIssuer(int firstValue) {
            this.nextValue = firstValue;
        }

        private PlayerId issue() {
            PlayerId issued = PlayerId.of(nextValue);
            nextValue++;
            return issued;
        }

        private int nextValue() {
            return nextValue;
        }
    }

    private static long streamSeed(long seed, String stream) {
        long streamId = SeedMixer.ofText(stream);
        return SeedMixer.mix(seed, streamId);
    }
}
