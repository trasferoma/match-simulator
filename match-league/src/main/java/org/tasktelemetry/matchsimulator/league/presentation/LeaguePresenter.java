package org.tasktelemetry.matchsimulator.league.presentation;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.dugout.RoleSkills;
import org.tasktelemetry.matchsimulator.dugout.RoleWording;
import org.tasktelemetry.matchsimulator.dugout.Skill;
import org.tasktelemetry.matchsimulator.dugout.StarRater;
import org.tasktelemetry.matchsimulator.dugout.StarScale;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.PlayerAttributes;
import org.tasktelemetry.matchsimulator.league.availability.Absences;
import org.tasktelemetry.matchsimulator.league.cup.UserCupMatch;
import org.tasktelemetry.matchsimulator.league.evolution.RosterEvolution;
import org.tasktelemetry.matchsimulator.league.evolution.SeasonEvolution;
import org.tasktelemetry.matchsimulator.league.generation.LeagueProfile;
import org.tasktelemetry.matchsimulator.league.history.SeasonHistory;
import org.tasktelemetry.matchsimulator.league.management.AmbitionClassifier;
import org.tasktelemetry.matchsimulator.league.management.DepartmentGrader;
import org.tasktelemetry.matchsimulator.league.management.message.ManagementMessage;
import org.tasktelemetry.matchsimulator.league.management.message.ManagementMessageSelector;
import org.tasktelemetry.matchsimulator.league.management.morale.MoraleProfile;
import org.tasktelemetry.matchsimulator.league.management.morale.TrainingChoice;
import org.tasktelemetry.matchsimulator.league.management.morale.TrainingChoiceExecutor;
import org.tasktelemetry.matchsimulator.league.market.FreeAgent;
import org.tasktelemetry.matchsimulator.league.message.LeagueMessages;
import org.tasktelemetry.matchsimulator.league.model.Ambition;
import org.tasktelemetry.matchsimulator.league.model.Cup;
import org.tasktelemetry.matchsimulator.league.model.Fixture;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;
import org.tasktelemetry.matchsimulator.league.model.PlayerId;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.model.TeamTier;
import org.tasktelemetry.matchsimulator.league.rating.PlayerKey;
import org.tasktelemetry.matchsimulator.league.rating.SeasonPerformance;
import org.tasktelemetry.matchsimulator.league.records.BrokenRecord;
import org.tasktelemetry.matchsimulator.league.records.CareerTotals;
import org.tasktelemetry.matchsimulator.league.records.RecordBook;
import org.tasktelemetry.matchsimulator.league.standings.Standings;
import org.tasktelemetry.matchsimulator.league.standings.StandingsCalculator;
import org.tasktelemetry.matchsimulator.league.standings.StandingsRow;
import org.tasktelemetry.matchsimulator.league.tracking.TeamTrackingDesk;
import org.tasktelemetry.matchsimulator.league.tracking.TrackedTeams;
import org.tasktelemetry.matchsimulator.league.transition.SeasonReview;
import org.tasktelemetry.matchsimulator.message.UserMessages;
import org.tasktelemetry.matchsimulator.summary.MatchRatings;
import org.tasktelemetry.matchsimulator.summary.PlayerRating;

public final class LeaguePresenter {

    private static final String PRESENTATION_RESOURCE = "/league/message/presentation_it.properties";
    private static final String NO_TEXT = "";
    private static final ContractView NO_CONTRACT = ContractView.none();
    private static final NegotiationView NO_NEGOTIATION = NegotiationView.none();
    private static final TransferSectionView NO_TRANSFER = TransferSectionView.none();
    private static final SaleSectionView NO_SALE = SaleSectionView.none();
    private static final int NO_CHOSEN_YEARS = 0;
    private static final int TENTHS_PER_POINT = 10;
    private static final TraitLevelProfile DEFAULT_TRAIT_LEVELS = TraitLevelProfile.defaults();

    private final UserMessages messages;
    private final RoleWording roleWording;
    private final StandingsCalculator standingsCalculator;
    private final StarRater starRater;
    private final RoleSkills roleSkills;
    private final LineupPresenter lineupPresenter;
    private final SeasonProgressPresenter seasonProgress;
    private final TraitWording traitWording;
    private final SeasonEvolutionPresenter evolutionPresenter;
    private final SeasonStartPresenter seasonStartPresenter;
    private final CupBoardPresenter cupBoardPresenter;
    private final AmbitionClassifier ambitionClassifier;
    private final ManagementPresenter managementPresenter;
    private final ManagementMessageSelector messageSelector;
    private final ManagementMessagePresenter messagePresenter;
    private final LeadersPresenter leadersPresenter;
    private final UserLeadersPresenter userLeadersPresenter;
    private final CoachPresenter coachPresenter;
    private final TrainingChoiceExecutor trainingExecutor;
    private final PastRatingsPresenter pastRatingsPresenter;
    private final SeasonHistoryPresenter historyPresenter;
    private final RoundAvailabilityPresenter roundAvailabilityPresenter;
    private final RoundSalesPresenter roundSalesPresenter;
    private final FinancesPresenter financesPresenter;
    private final ContractPresenter contractPresenter;
    private final NegotiationPresenter negotiationPresenter;
    private final MarketPresenter marketPresenter;
    private final TransferPresenter transferPresenter;
    private final TrackedTeamsPresenter trackedTeamsPresenter;
    private final TeamTrackingDesk trackingDesk;
    private final RecordBoardPresenter recordBoardPresenter;
    private final RecordNewsPresenter recordNewsPresenter;

    public LeaguePresenter(
            UserMessages leagueMessages,
            RoleWording roleWording,
            StandingsCalculator standings,
            StarRater stars,
            RoleSkills skills,
            LineupPresenter lineup,
            SeasonProgressPresenter progress) {
        this(leagueMessages, roleWording, standings, stars, skills, lineup, progress, DEFAULT_TRAIT_LEVELS);
    }

    public LeaguePresenter(
            UserMessages leagueMessages,
            RoleWording roleWording,
            StandingsCalculator standings,
            StarRater stars,
            RoleSkills skills,
            LineupPresenter lineup,
            SeasonProgressPresenter progress,
            TraitLevelProfile traitLevels) {
        this.messages = Objects.requireNonNull(leagueMessages, "league messages must not be null");
        this.roleWording = Objects.requireNonNull(roleWording, "role wording must not be null");
        this.standingsCalculator = Objects.requireNonNull(standings, "standings calculator must not be null");
        this.starRater = Objects.requireNonNull(stars, "star rater must not be null");
        this.roleSkills = Objects.requireNonNull(skills, "role skills must not be null");
        this.lineupPresenter = Objects.requireNonNull(lineup, "lineup presenter must not be null");
        this.seasonProgress = Objects.requireNonNull(progress, "season progress presenter must not be null");
        Objects.requireNonNull(traitLevels, "trait levels must not be null");
        this.traitWording = new TraitWording(leagueMessages, traitLevels);
        this.evolutionPresenter = new SeasonEvolutionPresenter(leagueMessages, roleWording, stars, traitLevels);
        this.cupBoardPresenter = CupBoardPresenter.standard(leagueMessages);
        this.ambitionClassifier = AmbitionClassifier.standard();
        this.managementPresenter = ManagementPresenter.standard(leagueMessages);
        ArrivedLineMapper arrivedLineMapper = new ArrivedLineMapper(leagueMessages, roleWording, stars,
                this.traitWording);
        this.seasonStartPresenter = SeasonStartPresenter.standard(leagueMessages, arrivedLineMapper,
                this.managementPresenter);
        this.messageSelector = ManagementMessageSelector.standard();
        this.messagePresenter = ManagementMessagePresenter.standard(leagueMessages);
        this.leadersPresenter = LeadersPresenter.standard(leagueMessages);
        this.userLeadersPresenter = UserLeadersPresenter.standard(leagueMessages);
        DepartmentGrader departmentGrader = new DepartmentGrader(stars);
        this.coachPresenter = new CoachPresenter(leagueMessages, departmentGrader, MoraleProfile.defaults());
        this.trainingExecutor = TrainingChoiceExecutor.standard();
        this.pastRatingsPresenter = new PastRatingsPresenter(leagueMessages);
        this.historyPresenter = new SeasonHistoryPresenter(leagueMessages, progress);
        this.roundAvailabilityPresenter = RoundAvailabilityPresenter.standard(leagueMessages);
        this.roundSalesPresenter = RoundSalesPresenter.standard(leagueMessages);
        this.financesPresenter = FinancesPresenter.standard(leagueMessages);
        this.contractPresenter = ContractPresenter.standard(leagueMessages);
        this.negotiationPresenter = NegotiationPresenter.standard(leagueMessages);
        this.marketPresenter = MarketPresenter.standard(leagueMessages, roleWording, stars);
        this.transferPresenter = TransferPresenter.standard(leagueMessages);
        this.trackedTeamsPresenter = TrackedTeamsPresenter.standard(leagueMessages, standings);
        this.trackingDesk = TeamTrackingDesk.standard();
        this.recordBoardPresenter = RecordBoardPresenter.standard(leagueMessages);
        this.recordNewsPresenter = new RecordNewsPresenter(leagueMessages, this.recordBoardPresenter);
    }

    public static LeaguePresenter italian() {
        UserMessages leagueMessages = italianMessages();
        UserMessages liveMessages = UserMessages.italian();
        RoleWording roleWording = new RoleWording(liveMessages);
        StandingsCalculator standings = new StandingsCalculator();
        RoleSkills skills = new RoleSkills();
        LeagueProfile leagueProfile = LeagueProfile.defaults();
        StarScale leagueScale = StarScaleDeriver.standard().derive(leagueProfile);
        StarRater stars = new StarRater(skills, leagueScale);
        LineupPresenter lineup = LineupPresenter.standard(leagueMessages, liveMessages, roleWording, stars,
                leagueScale);
        SeasonProgressPresenter progress = SeasonProgressPresenter.standard(leagueMessages);
        TraitLevelProfile traitLevels = TraitLevelProfile.defaults();
        return new LeaguePresenter(leagueMessages, roleWording, standings, stars, skills, lineup, progress,
                traitLevels);
    }

    public StarRater starRater() {
        return starRater;
    }

    public LineupPresenter lineupPresenter() {
        return lineupPresenter;
    }

    static UserMessages italianMessages() {
        return LeagueMessages.italian(PRESENTATION_RESOURCE);
    }

    public TeamChoiceView teamChoice(League league) {
        Objects.requireNonNull(league, "league must not be null");
        List<TeamChoiceGroupView> groups = league.groups().stream()
                .map(group -> describeChoiceGroup(league, group))
                .toList();
        return new TeamChoiceView(groups);
    }

    public LeagueHomeView home(Season season) {
        String userTeamName = userTeamNameOf(season);
        Optional<UserCupMatch> cupMatch = seasonProgress.waitingCupMatchOf(season);
        String roundHeading = cupMatch
                .map(seasonProgress::cupRoundHeadingOf)
                .orElseGet(() -> describeRound(season));
        String nextMatchLine = cupMatch
                .map(match -> seasonProgress.cupMatchLineOf(match, userTeamName))
                .orElseGet(() -> describeNextMatch(season, userTeamName));
        String lineupLine = lineupPresenter.lineupLine(season);
        boolean lineupReady = lineupPresenter.isLineupReady(season);
        String cupLine = seasonProgress.cupStatusLineOf(season, userTeamName);
        String standingsLine = cupMatch
                .map(match -> describeCupStandingsLine(season, userTeamName, match))
                .orElseGet(() -> describeLeagueStandingsLine(season, userTeamName));
        boolean hasCup = season.cup().isScheduled();
        String opponentName = cupMatch
                .map(match -> opponentOf(match.tie(), userTeamName))
                .orElseGet(() -> describeLeagueOpponent(season, userTeamName));
        String objectiveLine = managementPresenter.objectiveLineOf(season);
        boolean nextMatchIsCup = cupMatch.isPresent();
        return new LeagueHomeView(userTeamName, roundHeading, nextMatchLine, season.isOver(), lineupLine,
                lineupReady, cupLine, standingsLine, hasCup, opponentName, objectiveLine, nextMatchIsCup);
    }

    public Optional<CupBoardView> cup(Season season) {
        String userTeamName = userTeamNameOf(season);
        Cup cup = season.cup();
        return cupBoardPresenter.boardOf(cup, userTeamName);
    }

    public ManagementView management(Season season) {
        return managementPresenter.viewOf(season);
    }

    public Optional<ManagementMessageView> managementMessageAfterRound(Season season) {
        Optional<ManagementMessage> message = messageSelector.afterRound(season);
        return message.map(messagePresenter::viewOf);
    }

    public Optional<ManagementMessageView> managementMessageAfterCupTurn(Season season) {
        Optional<ManagementMessage> message = messageSelector.afterCupTurn(season);
        return message.map(messagePresenter::viewOf);
    }

    public FinancesView finances(Season season) {
        return financesPresenter.viewOf(season);
    }

    public Optional<String> expiringContractsWarning(Season season) {
        return contractPresenter.expiryWarningOf(season);
    }

    public RenewalResponseView renewContract(Season season, int playerIndex) {
        String text = contractPresenter.renew(season, playerIndex);
        PlayerDetailView player = playerDetail(season, playerIndex);
        return new RenewalResponseView(text, player);
    }

    public RenewalResponseView offerRenewal(Season season, int playerIndex, int years, int amountThousands) {
        String text = negotiationPresenter.offer(season, playerIndex, years, amountThousands);
        PlayerDetailView player = playerDetail(season, playerIndex, years);
        return new RenewalResponseView(text, player);
    }

    public RenewalResponseView reopenTalks(Season season, int playerIndex) {
        String text = negotiationPresenter.reopen(season, playerIndex);
        PlayerDetailView player = playerDetail(season, playerIndex);
        return new RenewalResponseView(text, player);
    }

    public MarketView market(Season season, MarketFilterView filter) {
        return marketPresenter.viewOf(season, filter);
    }

    public PlayerDetailView marketPlayerDetail(Season season, PlayerId id) {
        Objects.requireNonNull(id, "player id must not be null");
        String userTeamName = userTeamNameOf(season);
        LeagueTeam userTeam = season.league().teamNamed(userTeamName);
        int rosterIndex = userTeam.playerIds().indexOf(id);
        if (rosterIndex >= 0) {
            return playerDetail(season, rosterIndex);
        }
        Player player = marketPlayerOf(season, id);
        String ratingLine = describeRatingIfAny(season, id);
        PastRatingsView pastRatings = pastRatingsPresenter.viewOf(season.history(), id);
        TransferSectionView transfer = transferPresenter.transferOf(season, id);
        return describePlayer(player, NO_TEXT, ratingLine, pastRatings, NO_CONTRACT, NO_NEGOTIATION, transfer,
                NO_SALE);
    }

    public TransferResponseView buyPlayer(Season season, PlayerId id) {
        String text = transferPresenter.buy(season, id);
        PlayerDetailView detail = marketPlayerDetail(season, id);
        return new TransferResponseView(text, detail);
    }

    public TransferResponseView listPlayer(Season season, int playerIndex, int percent) {
        PlayerId id = userPlayerIdAt(season, playerIndex);
        String text = transferPresenter.list(season, id, percent);
        PlayerDetailView detail = playerDetail(season, playerIndex);
        return new TransferResponseView(text, detail);
    }

    public TransferResponseView withdrawPlayer(Season season, int playerIndex) {
        PlayerId id = userPlayerIdAt(season, playerIndex);
        String text = transferPresenter.withdraw(season, id);
        PlayerDetailView detail = playerDetail(season, playerIndex);
        return new TransferResponseView(text, detail);
    }

    public CoachView chooseTraining(Season season, TrainingChoice choice) {
        trainingExecutor.choose(season, choice);
        return coachPresenter.viewOf(season);
    }

    public CoachView coach(Season season) {
        return coachPresenter.viewOf(season);
    }

    public SeasonHistoryView history(Season season) {
        Objects.requireNonNull(season, "season must not be null");
        SeasonHistory history = season.history();
        String userTeamName = userTeamNameOf(season);
        return historyPresenter.viewOf(history, userTeamName);
    }

    public RecordBoardView records(RecordBook book, RecordBookStatus status, CareerTotals currentTotals) {
        return recordBoardPresenter.viewOf(book, status, currentTotals);
    }

    public Optional<RecordNewsView> recordNews(List<BrokenRecord> broken) {
        return recordNewsPresenter.viewOf(broken);
    }

    public Optional<RoundAvailabilityView> availabilityAfterRoundOf(Absences beforeTheRound,
            Season seasonAfterTheRound) {
        Objects.requireNonNull(beforeTheRound, "absences before the round must not be null");
        String userTeamName = userTeamNameOf(seasonAfterTheRound);
        LeagueTeam userTeam = seasonAfterTheRound.league().teamNamed(userTeamName);
        return roundAvailabilityPresenter.viewOf(beforeTheRound, seasonAfterTheRound, userTeam);
    }

    public Optional<RoundSalesView> salesAfterRoundOf(Season seasonAfterTheRound) {
        String userTeamName = userTeamNameOf(seasonAfterTheRound);
        return roundSalesPresenter.viewOf(seasonAfterTheRound, userTeamName);
    }

    public Optional<TeamTrackingView> teamTrackingOf(Season season, String teamName) {
        Objects.requireNonNull(season, "season must not be null");
        Objects.requireNonNull(teamName, "team name must not be null");
        return trackedTeamsPresenter.buttonOf(season, teamName);
    }

    public TeamTrackingView toggleTracking(Season season, String teamName) {
        trackingDesk.toggle(season, teamName);
        return trackedTeamsPresenter.buttonOfTrackableTeam(season, teamName);
    }

    public Optional<TrackedRoundView> trackedTeamsAfterRoundOf(Season season) {
        Objects.requireNonNull(season, "season must not be null");
        List<String> groupTitles = groupTitlesOf(season.league());
        return trackedTeamsPresenter.roundViewOf(season, groupTitles);
    }

    public SeasonReviewView seasonReview(Season finished) {
        SeasonReview review = seasonProgress.reviewOf(finished);
        String title = messages.text(LeagueText.SEASON_OVER_HEADING);
        String positionLine = describeFinalPosition(finished, review.userTeamName());
        String movementLine = seasonProgress.userMovementLineOf(review);
        String cupLine = seasonProgress.cupResultLineOf(review);
        String leadersTitle = userLeadersPresenter.titleOf();
        List<String> leadersLines = userLeadersPresenter.linesOf(finished, review.userTeamName());
        List<MovementLineView> movementLines = seasonProgress.movementLinesOf(review);
        return new SeasonReviewView(title, positionLine, movementLine, cupLine, leadersTitle, leadersLines,
                movementLines);
    }

    public StandingsBoardView standings(Season season) {
        String userTeamName = userTeamNameOf(season);
        League league = season.league();
        List<StandingsView> tables = league.groups().stream()
                .map(group -> describeTable(season, group, userTeamName, season.trackedTeams()))
                .toList();
        LeagueGroup userGroup = groupOfTeam(league, userTeamName);
        int userTableIndex = league.groups().indexOf(userGroup);
        return new StandingsBoardView(tables, userTableIndex);
    }

    public LeadersBoardView leaders(Season season) {
        Objects.requireNonNull(season, "season must not be null");
        List<String> groupTitles = groupTitlesOf(season.league());
        return leadersPresenter.boardOf(season, groupTitles);
    }

    public SquadView squad(Season season) {
        String userTeamName = userTeamNameOf(season);
        LeagueTeam team = season.league().teamNamed(userTeamName);
        List<SquadGroupView> groups = lineupPresenter.squadGroups(season,
                player -> contractPresenter.contractMarkOf(season, player));
        List<SquadGroupView> markedGroups = markPlayersOnSale(season, team, groups);
        return describeSquad(season.league(), team, markedGroups);
    }

    public SquadView squadOf(League league, String teamName) {
        LeagueTeam team = teamOf(league, teamName);
        List<SquadGroupView> groups = lineupPresenter.squadGroups(team.squad());
        return describeSquad(league, team, groups);
    }

    public SquadView squadBeforeTakeover(Season season, String teamName) {
        Objects.requireNonNull(season, "season must not be null");
        SquadView squad = squadOf(season.league(), teamName);
        List<String> placementLines = describePlacementLines(season, teamName);
        return squad.withPlacementLines(placementLines);
    }

    private List<String> describePlacementLines(Season season, String teamName) {
        SeasonHistory history = season.history();
        return historyPresenter.placementLinesOf(history, teamName);
    }

    public SquadView squadOf(Season season, String teamName) {
        String userTeamName = userTeamNameOf(season);
        if (userTeamName.equals(teamName)) {
            return squad(season);
        }
        return squadOf(season.league(), teamName);
    }

    public PlayerDetailView playerDetail(Season season, int playerIndex) {
        return playerDetail(season, playerIndex, NO_CHOSEN_YEARS);
    }

    public PlayerDetailView playerDetail(Season season, int playerIndex, int years) {
        String userTeamName = userTeamNameOf(season);
        LeagueTeam team = season.league().teamNamed(userTeamName);
        Player player = playerAt(team, playerIndex);
        String absenceLine = lineupPresenter.absenceLine(season, userTeamName, player);
        String ratingLine = describeSeasonRating(season, userTeamName, player);
        PastRatingsView pastRatings = describePastRatings(season, userTeamName, player);
        ContractView contract = contractPresenter.viewOf(season, player);
        NegotiationView negotiation = negotiationPresenter.viewOf(season, playerIndex, years);
        SaleSectionView sale = describeSale(season, team, player);
        return describePlayer(player, absenceLine, ratingLine, pastRatings, contract, negotiation, NO_TRANSFER,
                sale);
    }

    public PlayerDetailView playerDetailOf(League league, String teamName, int playerIndex) {
        LeagueTeam team = teamOf(league, teamName);
        Player player = playerAt(team, playerIndex);
        PastRatingsView noPastRatings = PastRatingsView.none();
        return describePlayer(player, NO_TEXT, NO_TEXT, noPastRatings, NO_CONTRACT, NO_NEGOTIATION, NO_TRANSFER,
                NO_SALE);
    }

    public PlayerDetailView playerDetailOf(Season season, String teamName, int playerIndex) {
        String userTeamName = userTeamNameOf(season);
        if (userTeamName.equals(teamName)) {
            return playerDetail(season, playerIndex);
        }
        return readOnlyPlayerDetail(season, teamName, playerIndex);
    }

    public PlayerDetailView readOnlyPlayerDetail(Season season, String teamName, int playerIndex) {
        LeagueTeam team = teamOf(season.league(), teamName);
        Player player = playerAt(team, playerIndex);
        String ratingLine = describeRatingIfAny(season, teamName, player);
        PastRatingsView pastRatings = describePastRatings(season, teamName, player);
        return describePlayer(player, NO_TEXT, ratingLine, pastRatings, NO_CONTRACT, NO_NEGOTIATION, NO_TRANSFER,
                NO_SALE);
    }

    public OptionalInt rosterIndexOf(League league, String teamName, String playerName) {
        Objects.requireNonNull(league, "league must not be null");
        Objects.requireNonNull(teamName, "team name must not be null");
        Objects.requireNonNull(playerName, "player name must not be null");
        Optional<LeagueTeam> team = findTeam(league, teamName);
        return team
                .map(found -> indexOfPlayer(found, playerName))
                .orElseGet(OptionalInt::empty);
    }

    public Set<PlayerKey> inspectablePlayers(League league, MatchRatings ratings) {
        Objects.requireNonNull(league, "league must not be null");
        Objects.requireNonNull(ratings, "ratings must not be null");
        Stream<PlayerRating> homeRatings = ratings.home().stream();
        Stream<PlayerRating> awayRatings = ratings.away().stream();
        Stream<PlayerRating> bothSides = Stream.concat(homeRatings, awayRatings);
        Set<PlayerKey> inspectable = bothSides
                .map(this::keyOf)
                .filter(key -> isInRoster(league, key))
                .collect(Collectors.toCollection(LinkedHashSet::new));
        return Collections.unmodifiableSet(inspectable);
    }

    public SeasonEvolutionView seasonEvolution(RosterEvolution evolution) {
        return evolutionPresenter.viewOf(evolution);
    }

    public SeasonEvolutionView seasonEvolution(SeasonEvolution evolution) {
        return evolutionPresenter.viewOfSeasonEvolution(evolution);
    }

    public Optional<SeasonStartView> seasonStart(SeasonEvolution evolution) {
        return seasonStartPresenter.viewOf(evolution);
    }

    private List<SquadGroupView> markPlayersOnSale(Season season, LeagueTeam team, List<SquadGroupView> groups) {
        if (!season.market().isOpen()) {
            return groups;
        }
        return groups.stream()
                .map(group -> markGroupOnSale(season, team, group))
                .toList();
    }

    private SquadGroupView markGroupOnSale(Season season, LeagueTeam team, SquadGroupView group) {
        List<SquadPlayerView> marked = group.players().stream()
                .map(player -> markIfOnSale(season, team, player))
                .toList();
        return new SquadGroupView(group.title(), marked);
    }

    private SquadPlayerView markIfOnSale(Season season, LeagueTeam team, SquadPlayerView player) {
        Optional<PlayerId> id = team.findIdOf(player.name());
        String saleMark = id
                .map(rostered -> transferPresenter.saleMarkOf(season, rostered))
                .orElse(NO_TEXT);
        return player.withSaleMark(saleMark);
    }

    private SaleSectionView describeSale(Season season, LeagueTeam team, Player player) {
        Optional<PlayerId> id = team.findIdOf(player.name());
        return id
                .map(rostered -> transferPresenter.saleOf(season, rostered))
                .orElse(NO_SALE);
    }

    private PlayerId userPlayerIdAt(Season season, int playerIndex) {
        String userTeamName = userTeamNameOf(season);
        LeagueTeam userTeam = season.league().teamNamed(userTeamName);
        Player player = playerAt(userTeam, playerIndex);
        return userTeam.idOf(player.name());
    }

    private Player marketPlayerOf(Season season, PlayerId id) {
        Optional<Player> rostered = season.league().playerOf(id);
        Optional<Player> freeAgent = season.market().freeAgentOf(id).map(FreeAgent::player);
        return rostered
                .or(() -> freeAgent)
                .orElseThrow(() -> new IllegalArgumentException(
                        "player " + id.value() + " is neither in a roster nor a free agent"));
    }

    private String describeRatingIfAny(Season season, PlayerId id) {
        Optional<SeasonPerformance> performance = season.ratings().performanceOf(id);
        return performance
                .map(this::describePerformance)
                .orElse(NO_TEXT);
    }

    private SquadView describeSquad(League league, LeagueTeam team, List<SquadGroupView> groups) {
        Squad squad = team.squad();
        String coachName = squad.coach().name();
        String coachLine = messages.text(LeagueText.COACH_LINE, coachName);
        String ambitionLabel = describeAmbitionOf(league, team);
        return new SquadView(squad.name(), coachLine, ambitionLabel, StarRater.MAX_STARS, groups);
    }

    private Optional<SeasonPerformance> seasonPerformanceOf(Season season, String teamName, Player player) {
        Optional<PlayerId> id = season.league().findIdOf(teamName, player.name());
        return id.flatMap(season.ratings()::performanceOf);
    }

    private String describeSeasonRating(Season season, String teamName, Player player) {
        Optional<SeasonPerformance> performance = seasonPerformanceOf(season, teamName, player);
        return performance
                .map(this::describePerformance)
                .orElseGet(() -> messages.text(LeagueText.NO_RATING_LINE));
    }

    private String describeRatingIfAny(Season season, String teamName, Player player) {
        Optional<SeasonPerformance> performance = seasonPerformanceOf(season, teamName, player);
        return performance
                .map(this::describePerformance)
                .orElse(NO_TEXT);
    }

    private PastRatingsView describePastRatings(Season season, String teamName, Player player) {
        SeasonHistory history = season.history();
        Optional<PlayerId> id = season.league().findIdOf(teamName, player.name());
        return id.map(rostered -> pastRatingsPresenter.viewOf(history, rostered))
                .orElseGet(PastRatingsView::none);
    }

    private PlayerKey keyOf(PlayerRating rating) {
        return new PlayerKey(rating.teamName(), rating.playerName());
    }

    private boolean isInRoster(League league, PlayerKey key) {
        OptionalInt index = rosterIndexOf(league, key.teamName(), key.playerName());
        return index.isPresent();
    }

    private Optional<LeagueTeam> findTeam(League league, String teamName) {
        return league.groups().stream()
                .flatMap(group -> group.teams().stream())
                .filter(team -> team.name().equals(teamName))
                .findFirst();
    }

    private OptionalInt indexOfPlayer(LeagueTeam team, String playerName) {
        List<Player> players = team.squad().players();
        return IntStream.range(0, players.size())
                .filter(index -> players.get(index).name().equals(playerName))
                .findFirst();
    }

    private String describePerformance(SeasonPerformance performance) {
        int averageTenths = performance.averageTenths();
        int wholePoints = averageTenths / TENTHS_PER_POINT;
        int tenths = averageTenths % TENTHS_PER_POINT;
        int matches = performance.matches();
        LeagueText line = matches == 1 ? LeagueText.RATING_LINE_ONE_MATCH : LeagueText.RATING_LINE_MANY_MATCHES;
        return messages.text(line, wholePoints, tenths, matches);
    }

    private PlayerDetailView describePlayer(Player player, String statusLine, String ratingLine,
            PastRatingsView pastRatings, ContractView contract, NegotiationView negotiation,
            TransferSectionView transfer, SaleSectionView sale) {
        String roleLabel = roleWording.describe(player.role());
        String ageLine = messages.text(LeagueText.AGE_LINE, player.age());
        int stars = starRater.starsOf(player);
        String keySkillsTitle = messages.text(LeagueText.KEY_SKILLS_TITLE);
        List<PlayerSkillView> keySkills = describeKeySkills(player);
        String otherSkillsTitle = messages.text(LeagueText.OTHER_SKILLS_TITLE);
        List<PlayerSkillView> otherSkills = describeOtherSkills(player);
        String growthLine = traitWording.growthLineOf(player);
        String resilienceLine = traitWording.resilienceLineOf(player);
        return new PlayerDetailView(player.name(), roleLabel, ageLine, stars, StarRater.MAX_STARS,
                keySkillsTitle, keySkills, otherSkillsTitle, otherSkills, statusLine, ratingLine, growthLine,
                resilienceLine, pastRatings, contract, negotiation, transfer, sale);
    }

    private LeagueTeam teamOf(League league, String teamName) {
        Objects.requireNonNull(league, "league must not be null");
        Objects.requireNonNull(teamName, "team name must not be null");
        return league.teamNamed(teamName);
    }

    private Player playerAt(LeagueTeam team, int playerIndex) {
        List<Player> players = team.squad().players();
        boolean indexInRoster = playerIndex >= 0 && playerIndex < players.size();
        if (!indexInRoster) {
            String message = "player index must be between 0 and " + (players.size() - 1) + ", was "
                    + playerIndex;
            throw new IllegalArgumentException(message);
        }
        return players.get(playerIndex);
    }

    private List<PlayerSkillView> describeKeySkills(Player player) {
        List<Skill> keySkills = roleSkills.keySkillsOf(player.role());
        return keySkills.stream()
                .map(skill -> describeSkill(skill, player))
                .toList();
    }

    private List<PlayerSkillView> describeOtherSkills(Player player) {
        return Arrays.stream(Skill.values())
                .filter(skill -> !roleSkills.isKeySkill(player.role(), skill))
                .map(skill -> describeSkill(skill, player))
                .toList();
    }

    private PlayerSkillView describeSkill(Skill skill, Player player) {
        String label = messages.text(skill);
        int value = skill.valueIn(player.attributes());
        return new PlayerSkillView(label, value, PlayerAttributes.MAX_VALUE);
    }

    private String userTeamNameOf(Season season) {
        Objects.requireNonNull(season, "season must not be null");
        return season.league().userTeam()
                .orElseThrow(() -> new IllegalArgumentException("the season league has no user team"));
    }

    private TeamChoiceGroupView describeChoiceGroup(League league, LeagueGroup group) {
        String title = describeTitle(league, group);
        List<TeamChoiceLineView> teams = group.teams().stream()
                .map(team -> describeChoiceLine(league, team))
                .toList();
        return new TeamChoiceGroupView(title, teams);
    }

    private TeamChoiceLineView describeChoiceLine(League league, LeagueTeam team) {
        String tierLabel = describeTierOf(team);
        String ambitionLabel = describeAmbitionOf(league, team);
        return new TeamChoiceLineView(team.name(), tierLabel, ambitionLabel);
    }

    private String describeTierOf(LeagueTeam team) {
        TeamTier tier = team.tier();
        return messages.text(tier);
    }

    private String describeAmbitionOf(League league, LeagueTeam team) {
        Ambition ambition = ambitionClassifier.ambitionOf(league, team.name());
        return messages.text(ambition);
    }

    private List<String> groupTitlesOf(League league) {
        return league.groups().stream()
                .map(group -> describeTitle(league, group))
                .toList();
    }

    private String describeTitle(League league, LeagueGroup group) {
        String division = group.division();
        long groupsInDivision = league.groups().stream()
                .filter(other -> other.division().equals(division))
                .count();
        boolean divisionHasOneGroup = groupsInDivision == 1;
        if (divisionHasOneGroup) {
            return messages.text(LeagueText.DIVISION_TITLE, division);
        }
        return messages.text(LeagueText.GROUP_TITLE, division, group.index());
    }

    private String describeRound(Season season) {
        if (season.isOver()) {
            return messages.text(LeagueText.SEASON_OVER_HEADING);
        }
        int nextRound = season.nextRound();
        return messages.text(LeagueText.ROUND_HEADING, nextRound);
    }

    private String describeNextMatch(Season season, String userTeamName) {
        if (season.isOver()) {
            return describeFinalPosition(season, userTeamName);
        }
        return describeUpcomingMatch(season, userTeamName);
    }

    private String describeUpcomingMatch(Season season, String userTeamName) {
        Fixture fixture = userFixtureOf(season);
        boolean userPlaysAtHome = fixture.home().equals(userTeamName);
        if (userPlaysAtHome) {
            return messages.text(LeagueText.NEXT_MATCH_HOME, fixture.away());
        }
        return messages.text(LeagueText.NEXT_MATCH_AWAY, fixture.home());
    }

    private String describeLeagueOpponent(Season season, String userTeamName) {
        if (season.isOver()) {
            return NO_TEXT;
        }
        Fixture fixture = userFixtureOf(season);
        return opponentOf(fixture, userTeamName);
    }

    private String describeFinalPosition(Season season, String userTeamName) {
        League league = season.league();
        LeagueGroup group = groupOfTeam(league, userTeamName);
        Standings standings = standingsCalculator.calculate(season, group);
        StandingsRow userRow = rowOfTeam(standings, userTeamName);
        String title = describeTitle(league, group);
        return messages.text(LeagueText.FINAL_POSITION, userRow.position(), title);
    }

    private boolean hasStandingsToShow(Season season) {
        boolean roundPlayed = season.closedRoundCount() > 0;
        return roundPlayed && !season.isOver();
    }

    private String describeLeagueStandingsLine(Season season, String userTeamName) {
        if (!hasStandingsToShow(season)) {
            return NO_TEXT;
        }
        Fixture fixture = userFixtureOf(season);
        String opponentName = opponentOf(fixture, userTeamName);
        int userPosition = positionOf(season, userTeamName);
        int opponentPosition = positionOf(season, opponentName);
        return messages.text(LeagueText.STANDINGS_LINE, userPosition, opponentName, opponentPosition);
    }

    private String describeCupStandingsLine(Season season, String userTeamName, UserCupMatch cupMatch) {
        if (!hasStandingsToShow(season)) {
            return NO_TEXT;
        }
        String opponentName = opponentOf(cupMatch.tie(), userTeamName);
        int userPosition = positionOf(season, userTeamName);
        String userTitle = groupTitleOf(season, userTeamName);
        int opponentPosition = positionOf(season, opponentName);
        String opponentTitle = groupTitleOf(season, opponentName);
        return messages.text(LeagueText.CUP_STANDINGS_LINE, userPosition, userTitle, opponentName,
                opponentPosition, opponentTitle);
    }

    private String opponentOf(Fixture fixture, String teamName) {
        boolean teamPlaysAtHome = fixture.home().equals(teamName);
        return teamPlaysAtHome ? fixture.away() : fixture.home();
    }

    private int positionOf(Season season, String teamName) {
        LeagueGroup group = groupOfTeam(season.league(), teamName);
        Standings standings = standingsCalculator.calculate(season, group);
        StandingsRow row = rowOfTeam(standings, teamName);
        return row.position();
    }

    private String groupTitleOf(Season season, String teamName) {
        League league = season.league();
        LeagueGroup group = groupOfTeam(league, teamName);
        return describeTitle(league, group);
    }

    private StandingsView describeTable(Season season, LeagueGroup group, String userTeamName,
            TrackedTeams trackedTeams) {
        String title = describeTitle(season.league(), group);
        Standings standings = standingsCalculator.calculate(season, group);
        List<StandingsLineView> lines = standings.rows().stream()
                .map(row -> describeLine(row, userTeamName, trackedTeams))
                .toList();
        return new StandingsView(title, lines);
    }

    private StandingsLineView describeLine(StandingsRow row, String userTeamName, TrackedTeams trackedTeams) {
        boolean isUserTeam = row.teamName().equals(userTeamName);
        boolean isTracked = trackedTeams.contains(row.teamName());
        return new StandingsLineView(row.position(), row.teamName(), row.played(), row.wins(), row.draws(),
                row.losses(), row.goalsFor(), row.goalsAgainst(), row.points(), isUserTeam, isTracked);
    }

    private Fixture userFixtureOf(Season season) {
        return season.userFixtureOfNextRound()
                .orElseThrow(() -> new IllegalStateException("the user team has no fixture in the next round"));
    }

    private LeagueGroup groupOfTeam(League league, String teamName) {
        return league.groups().stream()
                .filter(group -> group.teamNames().contains(teamName))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("no group of the league has the team " + teamName));
    }

    private StandingsRow rowOfTeam(Standings standings, String teamName) {
        return standings.rows().stream()
                .filter(row -> row.teamName().equals(teamName))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("the standings have no row for " + teamName));
    }
}
