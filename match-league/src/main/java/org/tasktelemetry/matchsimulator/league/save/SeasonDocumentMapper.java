package org.tasktelemetry.matchsimulator.league.save;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;

import org.tasktelemetry.matchsimulator.coach.config.CoachConfig;
import org.tasktelemetry.matchsimulator.coach.config.Formation;
import org.tasktelemetry.matchsimulator.coach.human.LineupDraft;
import org.tasktelemetry.matchsimulator.coach.human.LineupLetter;
import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.engine.team.DevelopmentTraits;
import org.tasktelemetry.matchsimulator.engine.team.PlayStyle;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.league.availability.Absence;
import org.tasktelemetry.matchsimulator.league.availability.AbsenceCause;
import org.tasktelemetry.matchsimulator.league.availability.Absences;
import org.tasktelemetry.matchsimulator.league.economy.LeagueEconomy;
import org.tasktelemetry.matchsimulator.league.generation.DevelopmentTraitsGenerator;
import org.tasktelemetry.matchsimulator.league.history.GroupTable;
import org.tasktelemetry.matchsimulator.league.history.SeasonHistory;
import org.tasktelemetry.matchsimulator.league.history.SeasonHonours;
import org.tasktelemetry.matchsimulator.league.history.SeasonRecord;
import org.tasktelemetry.matchsimulator.league.history.UserSeasonOutcome;
import org.tasktelemetry.matchsimulator.league.leaders.GoalkeeperRow;
import org.tasktelemetry.matchsimulator.league.leaders.GroupPodium;
import org.tasktelemetry.matchsimulator.league.leaders.ScorerRow;
import org.tasktelemetry.matchsimulator.league.leaders.SeasonPodiums;
import org.tasktelemetry.matchsimulator.league.management.ApprovalChange;
import org.tasktelemetry.matchsimulator.league.management.ApprovalReason;
import org.tasktelemetry.matchsimulator.league.management.ManagementApproval;
import org.tasktelemetry.matchsimulator.league.market.FreeAgent;
import org.tasktelemetry.matchsimulator.league.market.MarketChange;
import org.tasktelemetry.matchsimulator.league.market.TransferMarket;
import org.tasktelemetry.matchsimulator.league.model.Cup;
import org.tasktelemetry.matchsimulator.league.model.CupDecision;
import org.tasktelemetry.matchsimulator.league.model.CupSchedule;
import org.tasktelemetry.matchsimulator.league.model.CupTie;
import org.tasktelemetry.matchsimulator.league.model.CupTurnResult;
import org.tasktelemetry.matchsimulator.league.model.Fixture;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;
import org.tasktelemetry.matchsimulator.league.model.MatchResult;
import org.tasktelemetry.matchsimulator.league.model.PlayerId;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.model.SeasonCalendar;
import org.tasktelemetry.matchsimulator.league.model.TeamTier;
import org.tasktelemetry.matchsimulator.league.rating.PlayerKey;
import org.tasktelemetry.matchsimulator.league.rating.RatingLedger;
import org.tasktelemetry.matchsimulator.league.rating.SeasonPerformance;
import org.tasktelemetry.matchsimulator.league.save.SeasonDocument.AbsenceEntry;
import org.tasktelemetry.matchsimulator.league.save.SeasonDocument.ApprovalChangeEntry;
import org.tasktelemetry.matchsimulator.league.save.SeasonDocument.CareerProgressEntry;
import org.tasktelemetry.matchsimulator.league.save.SeasonDocument.ClosedRoundEntry;
import org.tasktelemetry.matchsimulator.league.save.SeasonDocument.CupEntry;
import org.tasktelemetry.matchsimulator.league.save.SeasonDocument.CupTieEntry;
import org.tasktelemetry.matchsimulator.league.save.SeasonDocument.CupTurnEntry;
import org.tasktelemetry.matchsimulator.league.save.SeasonDocument.EconomyEntry;
import org.tasktelemetry.matchsimulator.league.save.SeasonDocument.ExpectedPositionEntry;
import org.tasktelemetry.matchsimulator.league.save.SeasonDocument.FixtureEntry;
import org.tasktelemetry.matchsimulator.league.save.SeasonDocument.GoalkeeperEntry;
import org.tasktelemetry.matchsimulator.league.save.SeasonDocument.GroupEntry;
import org.tasktelemetry.matchsimulator.league.save.SeasonDocument.GroupPodiumEntry;
import org.tasktelemetry.matchsimulator.league.save.SeasonDocument.GroupTableEntry;
import org.tasktelemetry.matchsimulator.league.save.SeasonDocument.HonoursEntry;
import org.tasktelemetry.matchsimulator.league.save.SeasonDocument.LetterEntry;
import org.tasktelemetry.matchsimulator.league.save.SeasonDocument.LineupEntry;
import org.tasktelemetry.matchsimulator.league.save.SeasonDocument.ManagementApprovalEntry;
import org.tasktelemetry.matchsimulator.league.save.SeasonDocument.MarketEntry;
import org.tasktelemetry.matchsimulator.league.save.SeasonDocument.NegotiationEntry;
import org.tasktelemetry.matchsimulator.league.save.SeasonDocument.RatingEntry;
import org.tasktelemetry.matchsimulator.league.save.SeasonDocument.ResultEntry;
import org.tasktelemetry.matchsimulator.league.save.SeasonDocument.ScorerEntry;
import org.tasktelemetry.matchsimulator.league.save.SeasonDocument.SeasonRecordEntry;
import org.tasktelemetry.matchsimulator.league.save.SeasonDocument.TallyEntry;
import org.tasktelemetry.matchsimulator.league.save.SeasonDocument.TeamCupEntry;
import org.tasktelemetry.matchsimulator.league.save.SeasonDocument.TeamEntry;
import org.tasktelemetry.matchsimulator.league.save.SeasonDocument.TeamMoraleEntry;
import org.tasktelemetry.matchsimulator.league.save.SeasonDocument.TrainingEntry;
import org.tasktelemetry.matchsimulator.league.save.SeasonDocument.UserOutcomeEntry;
import org.tasktelemetry.matchsimulator.league.tally.SeasonTally;
import org.tasktelemetry.matchsimulator.league.tally.TallyLedger;
import org.tasktelemetry.matchsimulator.league.transition.CupResultKind;
import org.tasktelemetry.matchsimulator.league.transition.CupSummary;
import org.tasktelemetry.matchsimulator.teamfile.InvalidTeamFileException;
import org.tasktelemetry.matchsimulator.teamfile.TeamFileReader;
import org.tasktelemetry.matchsimulator.teamfile.TeamFileWriter;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class SeasonDocumentMapper {

    private static final String SEED_FIELD = "seed";
    private static final String NEXT_PLAYER_ID_FIELD = "nextPlayerId";
    private static final String GROUPS_FIELD = "groups";
    private static final String CLOSED_ROUNDS_FIELD = "closedRounds";
    private static final String ABSENCES_FIELD = "absences";
    private static final String USER_LINEUP_FIELD = "userLineup";
    private static final String USER_LINEUP_STYLE_FIELD = USER_LINEUP_FIELD + ".style";
    private static final String CUP_FIELD = "cup";
    private static final String CUP_TURNS_FIELD = CUP_FIELD + ".closedTurns";
    private static final String SEASON_NUMBER_FIELD = "seasonNumber";
    private static final String RATINGS_FIELD = "ratings";
    private static final String MANAGEMENT_FIELD = "managementApproval";
    private static final String MANAGEMENT_LAST_CLOSING_FIELD = MANAGEMENT_FIELD + ".lastClosingChanges";
    private static final String MANAGEMENT_RECENT_FIELD = MANAGEMENT_FIELD + ".recentChanges";
    private static final String HISTORY_FIELD = "history";
    private static final String TALLIES_FIELD = "tallies";
    private static final String LEAGUE_LOCATION = "league";

    private final TeamFileWriter squadWriter;
    private final TeamFileReader squadReader;
    private final SaveFileErrors errors;
    private final JsonMapper mapper = JsonMapper.builder().build();
    private final CoachConfig coachConfig = CoachConfig.defaults();
    private final DevelopmentTraitsGenerator traitsGenerator = DevelopmentTraitsGenerator.standard();
    private final OldSaveEconomyOpener oldSaveEconomyOpener = OldSaveEconomyOpener.standard();
    private final EconomyDocumentMapper economyMapper;
    private final NegotiationDocumentMapper negotiationMapper;
    private final MarketDocumentMapper marketMapper;
    private final MoraleDocumentMapper moraleMapper;
    private final TrainingDocumentMapper trainingMapper;
    private final TrackedTeamsDocumentMapper trackedTeamsMapper;
    private final ExpectedPositionsDocumentMapper expectedPositionsMapper;
    private final CareerProgressDocumentMapper careerProgressMapper;

    SeasonDocumentMapper(TeamFileWriter squadWriter, TeamFileReader squadReader, SaveFileErrors errors) {
        this.squadWriter = squadWriter;
        this.squadReader = squadReader;
        this.errors = errors;
        this.economyMapper = new EconomyDocumentMapper(errors);
        this.negotiationMapper = new NegotiationDocumentMapper(errors);
        this.marketMapper = new MarketDocumentMapper(errors);
        this.moraleMapper = new MoraleDocumentMapper(errors);
        this.trainingMapper = new TrainingDocumentMapper(errors);
        this.trackedTeamsMapper = new TrackedTeamsDocumentMapper(errors);
        this.expectedPositionsMapper = new ExpectedPositionsDocumentMapper(errors);
        this.careerProgressMapper = new CareerProgressDocumentMapper(errors);
    }

    static SeasonDocumentMapper italian() {
        TeamFileWriter squadWriter = TeamFileWriter.italian();
        TeamFileReader squadReader = TeamFileReader.italian();
        SaveFileErrors errors = SaveFileErrors.italian();
        return new SeasonDocumentMapper(squadWriter, squadReader, errors);
    }

    SeasonDocument toDocument(Season season) {
        League league = season.league();
        PlayerKeyMapper keys = new PlayerKeyMapper(league);
        List<GroupEntry> groups = toGroupEntries(league.groups());
        List<List<MatchResult>> closedResults = season.closedResults();
        List<ClosedRoundEntry> closedRounds = toClosedRoundEntries(closedResults);
        List<AbsenceEntry> absences = toAbsenceEntries(season.absences(), keys);
        Optional<LineupEntry> userLineup = toLineupEntry(season);
        LineupEntry rememberedLineup = userLineup.orElse(null);
        CupEntry cup = toCupEntry(season.cup());
        int seasonNumber = season.seasonNumber();
        List<RatingEntry> ratings = toRatingEntries(season.ratings(), keys);
        ManagementApprovalEntry management = toManagementApprovalEntryOfTheUser(season);
        List<SeasonRecordEntry> history = toHistoryEntries(season.history(), keys, season.market());
        List<TallyEntry> tallies = toTallyEntries(season.tallies(), keys);
        EconomyEntry economy = toEconomyEntry(season);
        NegotiationEntry negotiation = negotiationMapper.toEntry(season);
        MarketEntry market = marketMapper.toEntry(season);
        List<TeamMoraleEntry> morale = moraleMapper.toEntries(season);
        TrainingEntry training = trainingMapper.toEntry(season);
        List<String> trackedTeams = trackedTeamsMapper.toEntries(season);
        List<ExpectedPositionEntry> expectedPositions = expectedPositionsMapper.toEntries(season);
        CareerProgressEntry careerProgress = careerProgressMapper.toEntry(season);
        return new SeasonDocument(SeasonDocument.FORMAT_VERSION, league.seed(), league.userTeamName(), groups,
                closedRounds, absences, rememberedLineup, cup, seasonNumber, ratings, management, history,
                tallies, economy, negotiation, league.nextPlayerId(), market, morale, training, trackedTeams,
                expectedPositions, careerProgress);
    }

    private EconomyEntry toEconomyEntry(Season season) {
        return economyMapper.toEntry(season.league(), season.economy());
    }

    Season toSeason(SeasonDocument document) {
        Season season = toSeasonWithTheOpeningApproval(document);
        restoreManagementApproval(document, season);
        restoreTallies(document, season);
        restoreEconomy(document, season);
        negotiationMapper.restore(document, season);
        restoreMarket(document, season);
        moraleMapper.restore(document, season);
        trainingMapper.restore(document, season);
        trackedTeamsMapper.restore(document, season);
        expectedPositionsMapper.restore(document, season);
        restoreHistory(document, season);
        careerProgressMapper.restore(document, season);
        return season;
    }

    private void restoreMarket(SeasonDocument document, Season season) {
        marketMapper.restore(document, season);
        if (carriesMarket(document) || !season.economy().isOpen()) {
            return;
        }
        MarketChange opening = oldSaveEconomyOpener.openMarket(season);
        accept(MarketDocumentMapper.MARKET_FIELD, season::recordMarketChange, opening);
    }

    private void restoreEconomy(SeasonDocument document, Season season) {
        if (carriesEconomy(document)) {
            boolean carriesSizeTrack = carriesClubSizeTrack(document);
            restoreSavedEconomy(document.economy(), carriesSizeTrack, season);
            return;
        }
        openEconomyOfTheOldSave(season);
    }

    private void restoreSavedEconomy(EconomyEntry entry, boolean carriesSizeTrack, Season season) {
        if (entry == null) {
            return;
        }
        LeagueEconomy economy = economyMapper.toEconomy(season.league(), entry, carriesSizeTrack);
        economyMapper.record(season, economy);
    }

    private void openEconomyOfTheOldSave(Season season) {
        if (season.league().userTeam().isEmpty()) {
            return;
        }
        LeagueEconomy economy = oldSaveEconomyOpener.open(season);
        economyMapper.record(season, economy);
    }

    private Season toSeasonWithTheOpeningApproval(SeasonDocument document) {
        Long seed = requirePresent(document.seed(), SEED_FIELD);
        UnaryOperator<Squad> traitsRule = traitsRuleOf(document, seed);
        List<GroupEntry> groupEntries = requirePresent(document.groups(), GROUPS_FIELD);
        List<LeagueGroup> groups = translateEach(groupEntries, GROUPS_FIELD,
                (entry, field) -> toGroup(entry, field, traitsRule, document));
        League league = toLeague(document, seed, groups);
        List<ClosedRoundEntry> roundEntries = requirePresent(document.closedRounds(), CLOSED_ROUNDS_FIELD);
        List<List<MatchResult>> closedRounds = toClosedRounds(roundEntries);
        Season closedSeason = createSeason(league, closedRounds);
        Absences absences = toAbsences(document, league);
        Optional<LineupDraft> userLineup = toUserLineup(document, league);
        Cup cup = toCup(document, league, closedRounds);
        if (carriesRatings(document) && userLineup.isPresent()) {
            return toSeasonWithRatingsAndLineup(document, league, closedRounds, absences, cup, userLineup.get());
        }
        if (carriesRatings(document)) {
            return toSeasonWithRatings(document, league, closedRounds, absences, cup);
        }
        if (userLineup.isPresent()) {
            return createSeasonWithLineup(league, closedRounds, absences, userLineup.get(), cup);
        }
        if (carriesOnlyClosedRounds(absences, cup)) {
            return closedSeason;
        }
        return createSeasonWithAbsences(league, closedRounds, absences, cup);
    }

    private ManagementApprovalEntry toManagementApprovalEntryOfTheUser(Season season) {
        if (season.league().userTeam().isEmpty()) {
            return null;
        }
        ManagementApproval approval = season.managementApproval();
        return toManagementApprovalEntry(approval);
    }

    ManagementApprovalEntry toManagementApprovalEntry(ManagementApproval approval) {
        List<ApprovalChangeEntry> lastClosingChanges = toApprovalChangeEntries(approval.lastClosingChanges());
        List<ApprovalChangeEntry> recentChanges = toApprovalChangeEntries(approval.recentChanges());
        return new ManagementApprovalEntry(approval.valueTenths(), approval.winningStreak(),
                approval.losingStreak(), approval.lastClosingAppliedTenths(), lastClosingChanges, recentChanges);
    }

    private List<ApprovalChangeEntry> toApprovalChangeEntries(List<ApprovalChange> changes) {
        return changes.stream()
                .map(this::toApprovalChangeEntry)
                .toList();
    }

    private ApprovalChangeEntry toApprovalChangeEntry(ApprovalChange change) {
        String reason = change.reason().name();
        return new ApprovalChangeEntry(reason, change.deltaTenths(), change.arguments());
    }

    private List<SeasonRecordEntry> toHistoryEntries(SeasonHistory history, PlayerKeyMapper keys,
            TransferMarket market) {
        return history.records().stream()
                .map(record -> toSeasonRecordEntry(record, keys, market))
                .toList();
    }

    private SeasonRecordEntry toSeasonRecordEntry(SeasonRecord record, PlayerKeyMapper keys, TransferMarket market) {
        List<RatingEntry> ratings = toHistoryRatingEntries(record.ratings(), keys, market);
        UserOutcomeEntry outcome = record.userOutcome()
                .map(this::toUserOutcomeEntry)
                .orElse(null);
        List<GroupPodiumEntry> podiums = toGroupPodiumEntries(record.podiums());
        HonoursEntry honours = toHonoursEntry(record.honours());
        return new SeasonRecordEntry(record.seasonNumber(), ratings, outcome, podiums, honours);
    }

    private HonoursEntry toHonoursEntry(SeasonHonours honours) {
        List<GroupTableEntry> tables = honours.tables().stream()
                .map(this::toGroupTableEntry)
                .toList();
        String cupWinner = honours.cupWinner().orElse(null);
        List<TeamCupEntry> cupResults = toTeamCupEntries(honours.cupResults());
        return new HonoursEntry(tables, cupWinner, cupResults);
    }

    private List<TeamCupEntry> toTeamCupEntries(Map<String, CupSummary> cupResults) {
        Map<String, CupSummary> inTeamOrder = new TreeMap<>(cupResults);
        return inTeamOrder.entrySet().stream()
                .map(this::toTeamCupEntry)
                .toList();
    }

    private TeamCupEntry toTeamCupEntry(Map.Entry<String, CupSummary> result) {
        CupSummary cup = result.getValue();
        String cupKind = cup.kind().name();
        return new TeamCupEntry(result.getKey(), cupKind, cup.turn(), cup.survivorsAtStart());
    }

    private GroupTableEntry toGroupTableEntry(GroupTable table) {
        return new GroupTableEntry(table.division(), table.groupIndex(), table.teamsInFinishingOrder());
    }

    private List<GroupPodiumEntry> toGroupPodiumEntries(SeasonPodiums podiums) {
        return podiums.groups().stream()
                .map(this::toGroupPodiumEntry)
                .toList();
    }

    private GroupPodiumEntry toGroupPodiumEntry(GroupPodium podium) {
        List<ScorerEntry> scorers = podium.scorers().stream()
                .map(this::toScorerEntry)
                .toList();
        List<GoalkeeperEntry> goalkeepers = podium.goalkeepers().stream()
                .map(this::toGoalkeeperEntry)
                .toList();
        return new GroupPodiumEntry(podium.division(), podium.index(), scorers, goalkeepers);
    }

    private ScorerEntry toScorerEntry(ScorerRow row) {
        PlayerKey player = row.player();
        return new ScorerEntry(player.teamName(), player.playerName(), row.position(), row.goals(), row.minutes(),
                row.matches(), row.playerId().value());
    }

    private GoalkeeperEntry toGoalkeeperEntry(GoalkeeperRow row) {
        PlayerKey player = row.player();
        return new GoalkeeperEntry(player.teamName(), player.playerName(), row.position(), row.goalsConceded(),
                row.goalkeeperMinutes(), row.matches(), row.playerId().value());
    }

    private List<TallyEntry> toTallyEntries(TallyLedger ledger, PlayerKeyMapper keys) {
        return keys.entriesInSavedOrder(ledger.entries()).stream()
                .map(this::toTallyEntry)
                .toList();
    }

    private TallyEntry toTallyEntry(Map.Entry<PlayerKey, SeasonTally> tallied) {
        PlayerKey key = tallied.getKey();
        SeasonTally tally = tallied.getValue();
        return new TallyEntry(key.teamName(), key.playerName(), tally.matches(), tally.minutes(), tally.goals(),
                tally.goalkeeperMinutes(), tally.goalsConceded());
    }

    private UserOutcomeEntry toUserOutcomeEntry(UserSeasonOutcome outcome) {
        CupSummary cup = outcome.cup();
        String cupKind = cup.kind().name();
        return new UserOutcomeEntry(outcome.division(), outcome.finalPosition(), cupKind, cup.turn(),
                cup.survivorsAtStart());
    }

    private void restoreHistory(SeasonDocument document, Season season) {
        if (!carriesHistory(document)) {
            return;
        }
        List<SeasonRecordEntry> entries = requirePresent(document.history(), HISTORY_FIELD);
        BiFunction<SeasonRecordEntry, String, SeasonRecord> translation = recordTranslationOf(document, season);
        List<SeasonRecord> records = translateEach(entries, HISTORY_FIELD, translation);
        SeasonHistory history = construct(HISTORY_FIELD, () -> SeasonHistory.of(records));
        season.recordHistory(history);
    }

    private BiFunction<SeasonRecordEntry, String, SeasonRecord> recordTranslationOf(SeasonDocument document,
            Season season) {
        boolean byPlayerId = carriesHistoryPlayerIds(document);
        if (carriesHonours(document)) {
            boolean withCupResults = carriesCupResults(document);
            return (entry, field) -> toSeasonRecordWithHonours(entry, field, season, byPlayerId, withCupResults);
        }
        SeasonHonours noHonours = SeasonHonours.none();
        if (carriesTallies(document)) {
            return (entry, field) -> toSeasonRecordWithPodiums(entry, field, season, noHonours, byPlayerId);
        }
        SeasonPodiums noPodiums = SeasonPodiums.none();
        return (entry, field) -> toSeasonRecord(entry, field, season, noPodiums, noHonours, byPlayerId);
    }

    private SeasonRecord toSeasonRecordWithHonours(SeasonRecordEntry entry, String field, Season season,
            boolean byPlayerId, boolean withCupResults) {
        String honoursField = field + ".honours";
        SeasonHonours honours = toSeasonHonours(entry.honours(), honoursField, season.league(), withCupResults);
        return toSeasonRecordWithPodiums(entry, field, season, honours, byPlayerId);
    }

    private SeasonRecord toSeasonRecordWithPodiums(SeasonRecordEntry entry, String field, Season season,
            SeasonHonours honours, boolean byPlayerId) {
        String podiumsField = field + ".podiums";
        SeasonPodiums podiums = toSeasonPodiums(entry.podiums(), podiumsField, season, byPlayerId);
        return toSeasonRecord(entry, field, season, podiums, honours, byPlayerId);
    }

    private SeasonHonours toSeasonHonours(HonoursEntry listed, String field, League league,
            boolean withCupResults) {
        HonoursEntry entry = requirePresent(listed, field);
        String tablesField = field + ".tables";
        List<GroupTableEntry> tableEntries = requirePresent(entry.tables(), tablesField);
        List<GroupTable> tables = translateEach(tableEntries, tablesField,
                (table, tableField) -> toGroupTable(table, tableField, league));
        String cupWinnerField = field + ".cupWinner";
        Optional<String> cupWinner = Optional.ofNullable(entry.cupWinner())
                .map(team -> requireTeamOfTheLeague(team, cupWinnerField, league));
        if (!withCupResults) {
            return new SeasonHonours(tables, cupWinner);
        }
        String cupResultsField = field + ".cupResults";
        Map<String, CupSummary> cupResults = toCupResults(entry.cupResults(), cupResultsField, league);
        return new SeasonHonours(tables, cupWinner, cupResults);
    }

    private Map<String, CupSummary> toCupResults(List<TeamCupEntry> listed, String field, League league) {
        List<TeamCupEntry> entries = requirePresent(listed, field);
        List<Map.Entry<String, CupSummary>> results = translateEach(entries, field,
                (entry, entryField) -> toCupResult(entry, entryField, league));
        return construct(field, () -> indexByTeam(results));
    }

    private Map<String, CupSummary> indexByTeam(List<Map.Entry<String, CupSummary>> results) {
        Map<String, CupSummary> resultsByTeam = new TreeMap<>();
        for (Map.Entry<String, CupSummary> result : results) {
            CupSummary earlier = resultsByTeam.put(result.getKey(), result.getValue());
            requireSingleResult(earlier, result.getKey());
        }
        return resultsByTeam;
    }

    private void requireSingleResult(CupSummary earlier, String team) {
        if (earlier != null) {
            throw new IllegalStateException("team " + team + " has more than one cup result");
        }
    }

    private Map.Entry<String, CupSummary> toCupResult(TeamCupEntry entry, String field, League league) {
        String teamField = field + ".team";
        String listedTeam = requirePresent(entry.team(), teamField);
        String team = requireTeamOfTheLeague(listedTeam, teamField, league);
        CupSummary cup = toCupSummary(entry.cupKind(), entry.cupTurn(), entry.cupSurvivorsAtStart(), field);
        return Map.entry(team, cup);
    }

    private GroupTable toGroupTable(GroupTableEntry entry, String field, League league) {
        String divisionField = field + ".division";
        String division = requirePresent(entry.division(), divisionField);
        String indexField = field + ".index";
        Integer index = requirePresent(entry.index(), indexField);
        String teamsField = field + ".teams";
        List<String> listedTeams = requirePresent(entry.teams(), teamsField);
        List<String> teams = translateEach(listedTeams, teamsField,
                (team, teamField) -> requireTeamOfTheLeague(team, teamField, league));
        return construct(field, () -> new GroupTable(division, index, teams));
    }

    private SeasonPodiums toSeasonPodiums(List<GroupPodiumEntry> listed, String field, Season season,
            boolean byPlayerId) {
        List<GroupPodiumEntry> entries = requirePresent(listed, field);
        List<GroupPodium> groups = translateEach(entries, field,
                (entry, groupField) -> toGroupPodium(entry, groupField, season, byPlayerId));
        return construct(field, () -> new SeasonPodiums(groups));
    }

    private GroupPodium toGroupPodium(GroupPodiumEntry entry, String field, Season season, boolean byPlayerId) {
        String divisionField = field + ".division";
        String division = requirePresent(entry.division(), divisionField);
        String indexField = field + ".index";
        Integer index = requirePresent(entry.index(), indexField);
        String scorersField = field + ".scorers";
        List<ScorerRow> scorers = toScorerRows(entry.scorers(), scorersField, season, byPlayerId);
        String goalkeepersField = field + ".goalkeepers";
        List<GoalkeeperRow> goalkeepers = toGoalkeeperRows(entry.goalkeepers(), goalkeepersField, season,
                byPlayerId);
        return construct(field, () -> new GroupPodium(division, index, scorers, goalkeepers));
    }

    private List<ScorerRow> toScorerRows(List<ScorerEntry> listed, String field, Season season,
            boolean byPlayerId) {
        List<ScorerEntry> entries = requirePresent(listed, field);
        List<ScorerRow> rows = translateLeadingRows(entries, field,
                (row, rowField) -> toScorerRow(row, rowField, season, byPlayerId));
        List<PlayerKey> players = rows.stream()
                .map(ScorerRow::player)
                .toList();
        requireOneRowPerPlayer(players, field, "scorer");
        return rows;
    }

    private List<GoalkeeperRow> toGoalkeeperRows(List<GoalkeeperEntry> listed, String field, Season season,
            boolean byPlayerId) {
        List<GoalkeeperEntry> entries = requirePresent(listed, field);
        List<GoalkeeperRow> rows = translateLeadingRows(entries, field,
                (row, rowField) -> toGoalkeeperRow(row, rowField, season, byPlayerId));
        List<PlayerKey> players = rows.stream()
                .map(GoalkeeperRow::player)
                .toList();
        requireOneRowPerPlayer(players, field, "goalkeeper");
        return rows;
    }

    private void requireOneRowPerPlayer(List<PlayerKey> players, String field, String kind) {
        Set<PlayerKey> seen = new TreeSet<>();
        for (PlayerKey player : players) {
            if (!seen.add(player)) {
                String detail = "more than one " + kind + " row for " + player.playerName() + " of "
                        + player.teamName();
                throw errors.inconsistent(field, detail);
            }
        }
    }

    private Optional<ScorerRow> toScorerRow(ScorerEntry entry, String field, Season season, boolean byPlayerId) {
        PlayerKey player = toArchivedPlayerKey(entry.team(), entry.player(), field, season.league());
        String positionField = field + ".position";
        Integer position = requirePresent(entry.position(), positionField);
        String goalsField = field + ".goals";
        Integer goals = requirePresent(entry.goals(), goalsField);
        requireAtLeastOne(goals, goalsField);
        String minutesField = field + ".minutes";
        Integer minutes = requirePresent(entry.minutes(), minutesField);
        String matchesField = field + ".matches";
        Integer matches = requirePresent(entry.matches(), matchesField);
        requireAtLeastOne(matches, matchesField);
        Optional<PlayerId> playerId = archivedPlayerOf(entry.playerId(), player, field, season, byPlayerId);
        if (playerId.isEmpty()) {
            return Optional.empty();
        }
        ScorerRow row = construct(field, () -> new ScorerRow(position, playerId.get(), player, goals, minutes,
                matches));
        return Optional.of(row);
    }

    private Optional<GoalkeeperRow> toGoalkeeperRow(GoalkeeperEntry entry, String field, Season season,
            boolean byPlayerId) {
        PlayerKey player = toArchivedPlayerKey(entry.team(), entry.player(), field, season.league());
        String positionField = field + ".position";
        Integer position = requirePresent(entry.position(), positionField);
        String concededField = field + ".goalsConceded";
        Integer goalsConceded = requirePresent(entry.goalsConceded(), concededField);
        String goalkeeperMinutesField = field + ".goalkeeperMinutes";
        Integer goalkeeperMinutes = requirePresent(entry.goalkeeperMinutes(), goalkeeperMinutesField);
        requireAtLeastOne(goalkeeperMinutes, goalkeeperMinutesField);
        String matchesField = field + ".matches";
        Integer matches = requirePresent(entry.matches(), matchesField);
        requireAtLeastOne(matches, matchesField);
        int concededPer90Hundredths = construct(concededField,
                () -> GoalkeeperRow.concededPer90Hundredths(goalsConceded, goalkeeperMinutes));
        Optional<PlayerId> playerId = archivedPlayerOf(entry.playerId(), player, field, season, byPlayerId);
        if (playerId.isEmpty()) {
            return Optional.empty();
        }
        GoalkeeperRow row = construct(field, () -> new GoalkeeperRow(position, playerId.get(), player,
                goalsConceded, goalkeeperMinutes, concededPer90Hundredths, matches));
        return Optional.of(row);
    }

    private Optional<PlayerId> archivedPlayerOf(Integer listedId, PlayerKey key, String field, Season season,
            boolean byPlayerId) {
        if (!byPlayerId) {
            return idOfRosterPlayer(key, season.league());
        }
        return knownPlayerOf(listedId, key.playerName(), field, season);
    }

    private Optional<PlayerId> knownPlayerOf(Integer listedId, String playerName, String field, Season season) {
        String idField = field + ".playerId";
        Integer value = requirePresent(listedId, idField);
        PlayerId id = construct(idField, () -> PlayerId.of(value));
        Optional<String> knownName = nameOfTheKnownPlayer(id, season);
        boolean sameName = knownName.isPresent() && knownName.get().equals(playerName);
        if (!sameName) {
            return Optional.empty();
        }
        return Optional.of(id);
    }

    private Optional<String> nameOfTheKnownPlayer(PlayerId id, Season season) {
        Optional<Player> inTheRoster = season.league().playerOf(id);
        if (inTheRoster.isPresent()) {
            return inTheRoster.map(Player::name);
        }
        Optional<FreeAgent> onTheMarket = season.market().freeAgentOf(id);
        return onTheMarket.map(freeAgent -> freeAgent.player().name());
    }

    private void requireAtLeastOne(int value, String field) {
        if (value < 1) {
            throw errors.inconsistent(field, "the value must be at least 1, found " + value);
        }
    }

    private void restoreTallies(SeasonDocument document, Season season) {
        if (!carriesTallies(document)) {
            return;
        }
        List<TallyEntry> entries = requirePresent(document.tallies(), TALLIES_FIELD);
        List<Map.Entry<PlayerKey, SeasonTally>> tallies = translateEach(entries, TALLIES_FIELD,
                (entry, field) -> toTally(entry, field, season.league()));
        Map<PlayerKey, SeasonTally> onePerPlayer = collectOnePerPlayer(tallies, TALLIES_FIELD, "tally");
        Map<PlayerId, SeasonTally> byId = rosterIdsOf(onePerPlayer, season.league());
        TallyLedger ledger = TallyLedger.of(byId);
        season.recordTallies(ledger);
    }

    private Map.Entry<PlayerKey, SeasonTally> toTally(TallyEntry entry, String field, League league) {
        PlayerKey key = toPlayerKey(entry.team(), entry.player(), field, league);
        String matchesField = field + ".matches";
        Integer matches = requirePresent(entry.matches(), matchesField);
        String minutesField = field + ".minutes";
        Integer minutes = requirePresent(entry.minutes(), minutesField);
        String goalsField = field + ".goals";
        Integer goals = requirePresent(entry.goals(), goalsField);
        String goalkeeperMinutesField = field + ".goalkeeperMinutes";
        Integer goalkeeperMinutes = requirePresent(entry.goalkeeperMinutes(), goalkeeperMinutesField);
        String concededField = field + ".goalsConceded";
        Integer goalsConceded = requirePresent(entry.goalsConceded(), concededField);
        SeasonTally tally = construct(field,
                () -> new SeasonTally(matches, minutes, goals, goalkeeperMinutes, goalsConceded));
        return Map.entry(key, tally);
    }

    private SeasonRecord toSeasonRecord(SeasonRecordEntry entry, String field, Season season,
            SeasonPodiums podiums, SeasonHonours honours, boolean byPlayerId) {
        String numberField = field + ".seasonNumber";
        Integer seasonNumber = requirePresent(entry.seasonNumber(), numberField);
        requireBeforeTheSeason(seasonNumber, season.seasonNumber(), numberField);
        String ratingsField = field + ".ratings";
        List<RatingEntry> ratingEntries = requirePresent(entry.ratings(), ratingsField);
        RatingLedger ledger = toArchivedLedger(ratingEntries, ratingsField, season, byPlayerId);
        String outcomeField = field + ".outcome";
        Optional<UserSeasonOutcome> outcome = toUserOutcome(entry.outcome(), outcomeField, season.league());
        return construct(field, () -> new SeasonRecord(seasonNumber, ledger, outcome, podiums, honours));
    }

    private void requireBeforeTheSeason(int recordNumber, int seasonNumber, String field) {
        if (recordNumber >= seasonNumber) {
            String detail = "the record of season " + recordNumber
                    + " must come before the season that carries it (" + seasonNumber + ")";
            throw errors.inconsistent(field, detail);
        }
    }

    private RatingLedger toArchivedLedger(List<RatingEntry> ratingEntries, String field, Season season,
            boolean byPlayerId) {
        if (byPlayerId) {
            return toArchivedLedgerById(ratingEntries, field, season);
        }
        List<Map.Entry<PlayerKey, SeasonPerformance>> ratings = translateEach(ratingEntries, field,
                (rating, ratingField) -> toArchivedRating(rating, ratingField, season.league()));
        return ledgerOf(ratings, field, season.league());
    }

    private RatingLedger toArchivedLedgerById(List<RatingEntry> ratingEntries, String field, Season season) {
        List<Optional<Map.Entry<PlayerId, SeasonPerformance>>> ratings = translateEach(ratingEntries, field,
                (rating, ratingField) -> toArchivedRatingById(rating, ratingField, season));
        Map<PlayerId, SeasonPerformance> byId = new LinkedHashMap<>();
        for (Optional<Map.Entry<PlayerId, SeasonPerformance>> rating : ratings) {
            rating.ifPresent(found -> addOneRatingPerPlayer(byId, found, field));
        }
        return RatingLedger.of(byId);
    }

    private void addOneRatingPerPlayer(Map<PlayerId, SeasonPerformance> byId,
            Map.Entry<PlayerId, SeasonPerformance> rating, String field) {
        PlayerId id = rating.getKey();
        if (byId.containsKey(id)) {
            throw errors.inconsistent(field, "more than one rating for the player " + id.value());
        }
        byId.put(id, rating.getValue());
    }

    private Optional<Map.Entry<PlayerId, SeasonPerformance>> toArchivedRatingById(RatingEntry entry, String field,
            Season season) {
        String teamField = field + ".team";
        if (entry.team() != null) {
            String teamName = entry.team();
            construct(teamField, () -> season.league().teamNamed(teamName));
        }
        String playerField = field + ".player";
        String playerName = requirePresent(entry.player(), playerField);
        SeasonPerformance performance = toSeasonPerformance(entry, field);
        Optional<PlayerId> id = knownPlayerOf(entry.playerId(), playerName, field, season);
        return id.map(found -> Map.entry(found, performance));
    }

    private Map.Entry<PlayerKey, SeasonPerformance> toArchivedRating(RatingEntry entry, String field,
            League league) {
        PlayerKey key = toArchivedPlayerKey(entry.team(), entry.player(), field, league);
        SeasonPerformance performance = toSeasonPerformance(entry, field);
        return Map.entry(key, performance);
    }

    private Optional<UserSeasonOutcome> toUserOutcome(UserOutcomeEntry entry, String field, League league) {
        if (entry == null) {
            return Optional.empty();
        }
        requireUserTeamForOutcome(league, field);
        String divisionField = field + ".division";
        String division = requirePresent(entry.division(), divisionField);
        String positionField = field + ".finalPosition";
        Integer finalPosition = requirePresent(entry.finalPosition(), positionField);
        CupSummary cup = toCupSummary(entry.cupKind(), entry.cupTurn(), entry.cupSurvivorsAtStart(), field);
        UserSeasonOutcome outcome = construct(field, () -> new UserSeasonOutcome(division, finalPosition, cup));
        return Optional.of(outcome);
    }

    private void requireUserTeamForOutcome(League league, String field) {
        if (league.userTeam().isEmpty()) {
            throw errors.inconsistent(field, "an outcome is saved but the league has no user team");
        }
    }

    private CupSummary toCupSummary(String listedKind, Integer listedTurn, Integer listedSurvivors, String field) {
        String kindField = field + ".cupKind";
        String kindText = requirePresent(listedKind, kindField);
        CupResultKind kind = toEnum(CupResultKind.class, kindText, kindField);
        String turnField = field + ".cupTurn";
        Integer turn = requirePresent(listedTurn, turnField);
        String survivorsField = field + ".cupSurvivorsAtStart";
        Integer survivors = requirePresent(listedSurvivors, survivorsField);
        return construct(field, () -> new CupSummary(kind, turn, survivors));
    }

    private void restoreManagementApproval(SeasonDocument document, Season season) {
        if (!carriesManagement(document)) {
            return;
        }
        ManagementApprovalEntry entry = document.managementApproval();
        if (season.league().userTeam().isEmpty()) {
            requireNoManagementApproval(entry);
            return;
        }
        ManagementApprovalEntry present = requirePresent(entry, MANAGEMENT_FIELD);
        ManagementApproval approval = toManagementApproval(present);
        season.recordManagementApproval(approval);
    }

    private void requireNoManagementApproval(ManagementApprovalEntry entry) {
        if (entry != null) {
            throw errors.inconsistent(MANAGEMENT_FIELD, "an approval is saved but the league has no user team");
        }
    }

    private ManagementApproval toManagementApproval(ManagementApprovalEntry entry) {
        String valueField = MANAGEMENT_FIELD + ".valueTenths";
        Integer valueTenths = requirePresent(entry.valueTenths(), valueField);
        String winningField = MANAGEMENT_FIELD + ".winningStreak";
        Integer winningStreak = requirePresent(entry.winningStreak(), winningField);
        String losingField = MANAGEMENT_FIELD + ".losingStreak";
        Integer losingStreak = requirePresent(entry.losingStreak(), losingField);
        String appliedField = MANAGEMENT_FIELD + ".lastClosingAppliedTenths";
        Integer appliedTenths = requirePresent(entry.lastClosingAppliedTenths(), appliedField);
        List<ApprovalChange> lastClosingChanges = toApprovalChanges(entry.lastClosingChanges(),
                MANAGEMENT_LAST_CLOSING_FIELD);
        List<ApprovalChange> recentChanges = toApprovalChanges(entry.recentChanges(), MANAGEMENT_RECENT_FIELD);
        return construct(MANAGEMENT_FIELD, () -> new ManagementApproval(valueTenths, winningStreak, losingStreak,
                appliedTenths, lastClosingChanges, recentChanges));
    }

    private List<ApprovalChange> toApprovalChanges(List<ApprovalChangeEntry> listed, String field) {
        List<ApprovalChangeEntry> entries = requirePresent(listed, field);
        return translateEach(entries, field, this::toApprovalChange);
    }

    private ApprovalChange toApprovalChange(ApprovalChangeEntry entry, String field) {
        String reasonField = field + ".reason";
        String reasonText = requirePresent(entry.reason(), reasonField);
        ApprovalReason reason = toEnum(ApprovalReason.class, reasonText, reasonField);
        String deltaField = field + ".deltaTenths";
        Integer deltaTenths = requirePresent(entry.deltaTenths(), deltaField);
        String argumentsField = field + ".arguments";
        List<String> listedArguments = requirePresent(entry.arguments(), argumentsField);
        List<String> arguments = translateEach(listedArguments, argumentsField, (argument, argumentField) -> argument);
        return construct(field, () -> new ApprovalChange(reason, deltaTenths, arguments));
    }

    private Season toSeasonWithRatings(SeasonDocument document, League league, List<List<MatchResult>> closedRounds,
            Absences absences, Cup cup) {
        int seasonNumber = toSeasonNumber(document);
        RatingLedger ratings = toRatingLedger(document, league);
        return construct(ABSENCES_FIELD, () -> new Season(league, closedRounds, absences, cup, seasonNumber, ratings));
    }

    private Season toSeasonWithRatingsAndLineup(SeasonDocument document, League league,
            List<List<MatchResult>> closedRounds, Absences absences, Cup cup, LineupDraft userLineup) {
        int seasonNumber = toSeasonNumber(document);
        RatingLedger ratings = toRatingLedger(document, league);
        return construct(ABSENCES_FIELD,
                () -> new Season(league, closedRounds, absences, cup, userLineup, seasonNumber, ratings));
    }

    private int toSeasonNumber(SeasonDocument document) {
        Integer seasonNumber = requirePresent(document.seasonNumber(), SEASON_NUMBER_FIELD);
        if (seasonNumber < SeasonDocument.FIRST_SEASON_NUMBER) {
            String detail = "the season number starts from " + SeasonDocument.FIRST_SEASON_NUMBER + ", found "
                    + seasonNumber;
            throw errors.inconsistent(SEASON_NUMBER_FIELD, detail);
        }
        return seasonNumber;
    }

    private List<RatingEntry> toRatingEntries(RatingLedger ledger, PlayerKeyMapper keys) {
        return keys.entriesInSavedOrder(ledger.entries()).stream()
                .map(this::toRatingEntry)
                .toList();
    }

    private RatingEntry toRatingEntry(Map.Entry<PlayerKey, SeasonPerformance> rating) {
        PlayerKey key = rating.getKey();
        SeasonPerformance performance = rating.getValue();
        return new RatingEntry(key.teamName(), key.playerName(), performance.matches(), performance.minutes(),
                performance.ratingMinutesSum(), null);
    }

    private List<RatingEntry> toHistoryRatingEntries(RatingLedger ledger, PlayerKeyMapper keys,
            TransferMarket market) {
        Comparator<Map.Entry<PlayerId, SeasonPerformance>> byPlayerId = Map.Entry.comparingByKey();
        return ledger.entries().entrySet().stream()
                .sorted(byPlayerId)
                .map(rating -> toHistoryRatingEntry(rating, keys, market))
                .flatMap(Optional::stream)
                .toList();
    }

    private Optional<RatingEntry> toHistoryRatingEntry(Map.Entry<PlayerId, SeasonPerformance> rating,
            PlayerKeyMapper keys, TransferMarket market) {
        PlayerId id = rating.getKey();
        SeasonPerformance performance = rating.getValue();
        Optional<PlayerKey> inTheRoster = keys.keyOf(id);
        if (inTheRoster.isPresent()) {
            PlayerKey key = inTheRoster.get();
            RatingEntry rosterEntry = toHistoryRatingEntry(key.teamName(), key.playerName(), id, performance);
            return Optional.of(rosterEntry);
        }
        Optional<FreeAgent> onTheMarket = market.freeAgentOf(id);
        return onTheMarket.map(freeAgent -> toMarketRatingEntry(freeAgent, performance));
    }

    private RatingEntry toMarketRatingEntry(FreeAgent freeAgent, SeasonPerformance performance) {
        String playerName = freeAgent.player().name();
        return toHistoryRatingEntry(null, playerName, freeAgent.id(), performance);
    }

    private RatingEntry toHistoryRatingEntry(String teamName, String playerName, PlayerId id,
            SeasonPerformance performance) {
        return new RatingEntry(teamName, playerName, performance.matches(), performance.minutes(),
                performance.ratingMinutesSum(), id.value());
    }

    private RatingLedger toRatingLedger(SeasonDocument document, League league) {
        List<RatingEntry> ratingEntries = requirePresent(document.ratings(), RATINGS_FIELD);
        List<Map.Entry<PlayerKey, SeasonPerformance>> ratings = translateEach(ratingEntries, RATINGS_FIELD,
                (entry, field) -> toRating(entry, field, league));
        return ledgerOf(ratings, RATINGS_FIELD, league);
    }

    private Map.Entry<PlayerKey, SeasonPerformance> toRating(RatingEntry entry, String field, League league) {
        PlayerKey key = toPlayerKey(entry.team(), entry.player(), field, league);
        SeasonPerformance performance = toSeasonPerformance(entry, field);
        return Map.entry(key, performance);
    }

    private PlayerKey toPlayerKey(String teamValue, String playerValue, String field, League league) {
        PlayerKey key = toArchivedPlayerKey(teamValue, playerValue, field, league);
        LeagueTeam team = league.teamNamed(key.teamName());
        String playerField = field + ".player";
        requirePlayerInTheRoster(team, key.playerName(), playerField);
        return key;
    }

    private PlayerKey toArchivedPlayerKey(String teamValue, String playerValue, String field, League league) {
        String teamField = field + ".team";
        String teamName = requirePresent(teamValue, teamField);
        LeagueTeam team = construct(teamField, () -> league.teamNamed(teamName));
        String playerField = field + ".player";
        String playerName = requirePresent(playerValue, playerField);
        return construct(field, () -> new PlayerKey(team.name(), playerName));
    }

    private SeasonPerformance toSeasonPerformance(RatingEntry entry, String field) {
        String matchesField = field + ".matches";
        Integer matches = requirePresent(entry.matches(), matchesField);
        String minutesField = field + ".minutes";
        Integer minutes = requirePresent(entry.minutes(), minutesField);
        String sumField = field + ".ratingMinutesSum";
        Long ratingMinutesSum = requirePresent(entry.ratingMinutesSum(), sumField);
        return construct(field, () -> new SeasonPerformance(matches, minutes, ratingMinutesSum));
    }

    private void requirePlayerInTheRoster(LeagueTeam team, String playerName, String field) {
        boolean inTheRoster = team.squad().players().stream()
                .anyMatch(player -> player.name().equals(playerName));
        if (!inTheRoster) {
            throw errors.inconsistent(field, "unknown player of " + team.name() + ": " + playerName);
        }
    }

    private RatingLedger ledgerOf(List<Map.Entry<PlayerKey, SeasonPerformance>> ratings, String field,
            League league) {
        Map<PlayerKey, SeasonPerformance> onePerPlayer = collectOnePerPlayer(ratings, field, "rating");
        Map<PlayerId, SeasonPerformance> byId = rosterIdsOf(onePerPlayer, league);
        return RatingLedger.of(byId);
    }

    private <V> Map<PlayerId, V> rosterIdsOf(Map<PlayerKey, V> entries, League league) {
        Map<PlayerId, V> byId = new LinkedHashMap<>();
        for (Map.Entry<PlayerKey, V> entry : entries.entrySet()) {
            Optional<PlayerId> id = idOfRosterPlayer(entry.getKey(), league);
            if (id.isPresent()) {
                byId.put(id.get(), entry.getValue());
            }
        }
        return byId;
    }

    private Optional<PlayerId> idOfRosterPlayer(PlayerKey key, League league) {
        LeagueTeam team = league.teamNamed(key.teamName());
        if (!isInTheRoster(team, key.playerName())) {
            return Optional.empty();
        }
        PlayerId id = team.idOf(key.playerName());
        return Optional.of(id);
    }

    private boolean isInTheRoster(LeagueTeam team, String playerName) {
        return team.squad().players().stream()
                .anyMatch(player -> player.name().equals(playerName));
    }

    private <V> Map<PlayerKey, V> collectOnePerPlayer(List<Map.Entry<PlayerKey, V>> entries, String field,
            String kind) {
        Map<PlayerKey, V> collected = new LinkedHashMap<>();
        for (Map.Entry<PlayerKey, V> entry : entries) {
            requireNotCollectedYet(collected, entry.getKey(), field, kind);
            collected.put(entry.getKey(), entry.getValue());
        }
        return collected;
    }

    private void requireNotCollectedYet(Map<PlayerKey, ?> collected, PlayerKey key, String field, String kind) {
        if (collected.containsKey(key)) {
            String detail = "more than one " + kind + " for " + key.playerName() + " of " + key.teamName();
            throw errors.inconsistent(field, detail);
        }
    }

    private UnaryOperator<Squad> traitsRuleOf(SeasonDocument document, long seed) {
        if (carriesTraits(document)) {
            return UnaryOperator.identity();
        }
        return squad -> withGeneratedTraits(squad, seed);
    }

    private Squad withGeneratedTraits(Squad squad, long seed) {
        List<Player> players = squad.players().stream()
                .map(player -> withGeneratedTraits(player, squad.name(), seed))
                .toList();
        return new Squad(squad.name(), squad.coach(), players);
    }

    private Player withGeneratedTraits(Player player, String teamName, long seed) {
        DevelopmentTraits traits = traitsGenerator.traitsFor(seed, teamName, player.name());
        return player.withTraits(traits);
    }

    CupEntry toCupEntry(Cup cup) {
        List<Integer> turnsAfterRound = cup.schedule().turnsAfterRound();
        List<CupTurnEntry> closedTurns = cup.closedTurns().stream()
                .map(this::toCupTurnEntry)
                .toList();
        return new CupEntry(turnsAfterRound, closedTurns);
    }

    private CupTurnEntry toCupTurnEntry(CupTurnResult turn) {
        List<CupTieEntry> ties = turn.ties().stream()
                .map(this::toCupTieEntry)
                .toList();
        return new CupTurnEntry(turn.turn(), ties, turn.byes());
    }

    private CupTieEntry toCupTieEntry(CupTie tie) {
        String decision = tie.decision().name();
        return new CupTieEntry(tie.home(), tie.away(), tie.homeGoals(), tie.awayGoals(), tie.homeShootoutGoals(),
                tie.awayShootoutGoals(), tie.winner(), decision);
    }

    private List<GroupEntry> toGroupEntries(List<LeagueGroup> groups) {
        return groups.stream()
                .map(this::toGroupEntry)
                .toList();
    }

    private GroupEntry toGroupEntry(LeagueGroup group) {
        List<TeamEntry> teams = toTeamEntries(group.teams());
        List<List<FixtureEntry>> calendar = toCalendarEntries(group.calendar());
        return new GroupEntry(group.division(), group.index(), teams, calendar);
    }

    private List<TeamEntry> toTeamEntries(List<LeagueTeam> teams) {
        return teams.stream()
                .map(this::toTeamEntry)
                .toList();
    }

    private TeamEntry toTeamEntry(LeagueTeam team) {
        String squadText = squadWriter.toText(team.squad());
        JsonNode squad = mapper.readTree(squadText);
        List<Integer> playerIds = team.playerIds().stream()
                .map(PlayerId::value)
                .toList();
        return new TeamEntry(team.tier(), squad, playerIds);
    }

    private List<List<FixtureEntry>> toCalendarEntries(SeasonCalendar calendar) {
        return calendar.rounds().stream()
                .map(this::toFixtureEntries)
                .toList();
    }

    private List<FixtureEntry> toFixtureEntries(List<Fixture> round) {
        return round.stream()
                .map(this::toFixtureEntry)
                .toList();
    }

    private FixtureEntry toFixtureEntry(Fixture fixture) {
        return new FixtureEntry(fixture.home(), fixture.away());
    }

    private List<ClosedRoundEntry> toClosedRoundEntries(List<List<MatchResult>> closedRounds) {
        List<ClosedRoundEntry> entries = new ArrayList<>();
        for (int index = 0; index < closedRounds.size(); index++) {
            int round = index + 1;
            List<MatchResult> results = closedRounds.get(index);
            ClosedRoundEntry entry = toClosedRoundEntry(round, results);
            entries.add(entry);
        }
        return entries;
    }

    private ClosedRoundEntry toClosedRoundEntry(int round, List<MatchResult> results) {
        List<ResultEntry> resultEntries = results.stream()
                .map(this::toResultEntry)
                .toList();
        return new ClosedRoundEntry(round, resultEntries);
    }

    private ResultEntry toResultEntry(MatchResult result) {
        return new ResultEntry(result.home(), result.away(), result.homeGoals(), result.awayGoals());
    }

    private List<AbsenceEntry> toAbsenceEntries(Absences absences, PlayerKeyMapper keys) {
        return absences.entries().stream()
                .map(entry -> toAbsenceEntry(entry, keys))
                .toList();
    }

    private AbsenceEntry toAbsenceEntry(Absences.Entry entry, PlayerKeyMapper keys) {
        PlayerKey key = keys.keyOf(entry.playerId()).orElseThrow();
        Absence absence = entry.absence();
        String cause = absence.cause().name();
        return new AbsenceEntry(key.teamName(), key.playerName(), cause, absence.returnRound());
    }

    private Optional<LineupEntry> toLineupEntry(Season season) {
        Optional<LineupDraft> remembered = season.userLineup();
        if (remembered.isEmpty()) {
            return Optional.empty();
        }
        LineupDraft draft = remembered.get();
        String formation = writableFormationLabel(draft.formation());
        List<Player> roster = userRosterOf(season.league());
        List<LetterEntry> letters = toLetterEntries(draft, roster);
        String style = styleNameOf(draft);
        LineupEntry lineup = new LineupEntry(formation, letters, style);
        return Optional.of(lineup);
    }

    private String styleNameOf(LineupDraft draft) {
        return draft.style()
                .map(PlayStyle::name)
                .orElse(null);
    }

    private String writableFormationLabel(Formation formation) {
        String label = formation.label();
        if (findFormation(label).isEmpty()) {
            throw new IllegalStateException("the remembered lineup uses the formation " + label
                    + ", which is not in the formation catalog");
        }
        return label;
    }

    private List<LetterEntry> toLetterEntries(LineupDraft draft, List<Player> roster) {
        List<LetterEntry> entries = new ArrayList<>();
        for (Player player : roster) {
            LineupLetter letter = draft.letters().get(player);
            if (letter != null) {
                LetterEntry entry = new LetterEntry(player.name(), letter.name());
                entries.add(entry);
            }
        }
        return entries;
    }

    private List<Player> userRosterOf(League league) {
        String userTeamName = league.userTeamName();
        LeagueTeam userTeam = league.teamNamed(userTeamName);
        return userTeam.squad().players();
    }

    private LeagueGroup toGroup(GroupEntry entry, String field, UnaryOperator<Squad> traitsRule,
            SeasonDocument document) {
        String divisionField = field + ".division";
        String division = requirePresent(entry.division(), divisionField);
        String indexField = field + ".index";
        Integer index = requirePresent(entry.index(), indexField);
        String teamsField = field + ".teams";
        List<TeamEntry> teamEntries = requirePresent(entry.teams(), teamsField);
        List<LeagueTeam> teams = translateEach(teamEntries, teamsField,
                (teamEntry, teamField) -> toTeam(teamEntry, teamField, traitsRule, document));
        String calendarField = field + ".calendar";
        List<List<FixtureEntry>> roundEntries = requirePresent(entry.calendar(), calendarField);
        SeasonCalendar calendar = toCalendar(roundEntries, calendarField);
        return construct(field, () -> new LeagueGroup(division, index, teams, calendar));
    }

    private LeagueTeam toTeam(TeamEntry entry, String field, UnaryOperator<Squad> traitsRule,
            SeasonDocument document) {
        String tierField = field + ".tier";
        TeamTier tier = requirePresent(entry.tier(), tierField);
        String squadField = field + ".squad";
        Squad readSquad = toSquad(entry.squad(), squadField);
        Squad squad = traitsRule.apply(readSquad);
        List<PlayerId> playerIds = toPlayerIds(entry, field, document);
        return construct(field, () -> new LeagueTeam(squad, tier, playerIds));
    }

    private List<PlayerId> toPlayerIds(TeamEntry entry, String field, SeasonDocument document) {
        if (!carriesPlayerIds(document)) {
            return List.of();
        }
        String idsField = field + ".playerIds";
        List<Integer> listed = requirePresent(entry.playerIds(), idsField);
        return translateEach(listed, idsField, (value, idField) -> construct(idField, () -> PlayerId.of(value)));
    }

    private Squad toSquad(JsonNode node, String field) {
        if (node == null || node.isNull()) {
            throw errors.missingField(field);
        }
        String squadText = mapper.writeValueAsString(node);
        try {
            return squadReader.readText(squadText, field);
        } catch (InvalidTeamFileException exception) {
            throw errors.invalidSquad(exception);
        }
    }

    private SeasonCalendar toCalendar(List<List<FixtureEntry>> roundEntries, String field) {
        List<List<Fixture>> rounds = translateEach(roundEntries, field, this::toRound);
        return new SeasonCalendar(rounds);
    }

    private List<Fixture> toRound(List<FixtureEntry> fixtureEntries, String field) {
        return translateEach(fixtureEntries, field, this::toFixture);
    }

    private Fixture toFixture(FixtureEntry entry, String field) {
        String homeField = field + ".home";
        String home = requirePresent(entry.home(), homeField);
        String awayField = field + ".away";
        String away = requirePresent(entry.away(), awayField);
        return construct(field, () -> new Fixture(home, away));
    }

    private List<List<MatchResult>> toClosedRounds(List<ClosedRoundEntry> entries) {
        List<List<MatchResult>> closedRounds = new ArrayList<>();
        for (int index = 0; index < entries.size(); index++) {
            String field = CLOSED_ROUNDS_FIELD + "[" + index + "]";
            ClosedRoundEntry listed = entries.get(index);
            ClosedRoundEntry entry = requirePresent(listed, field);
            List<MatchResult> results = toClosedRound(entry, index + 1, field);
            closedRounds.add(results);
        }
        return closedRounds;
    }

    private List<MatchResult> toClosedRound(ClosedRoundEntry entry, int expectedRound, String field) {
        String roundField = field + ".round";
        Integer round = requirePresent(entry.round(), roundField);
        requireExpectedRound(round, expectedRound, roundField);
        String resultsField = field + ".results";
        List<ResultEntry> resultEntries = requirePresent(entry.results(), resultsField);
        return translateEach(resultEntries, resultsField,
                (resultEntry, resultField) -> toResult(expectedRound, resultEntry, resultField));
    }

    private void requireExpectedRound(int round, int expectedRound, String field) {
        if (round != expectedRound) {
            String detail = "round " + round + " found where round " + expectedRound
                    + " was expected, closed rounds must be consecutive from 1";
            throw errors.inconsistent(field, detail);
        }
    }

    private MatchResult toResult(int round, ResultEntry entry, String field) {
        String homeField = field + ".home";
        String home = requirePresent(entry.home(), homeField);
        String awayField = field + ".away";
        String away = requirePresent(entry.away(), awayField);
        String homeGoalsField = field + ".homeGoals";
        Integer homeGoals = requirePresent(entry.homeGoals(), homeGoalsField);
        String awayGoalsField = field + ".awayGoals";
        Integer awayGoals = requirePresent(entry.awayGoals(), awayGoalsField);
        return construct(field, () -> new MatchResult(round, home, away, homeGoals, awayGoals));
    }

    private Cup toCup(SeasonDocument document, League league, List<List<MatchResult>> closedRounds) {
        if (!carriesCup(document)) {
            return Cup.none();
        }
        CupEntry entry = requirePresent(document.cup(), CUP_FIELD);
        String scheduleField = CUP_FIELD + ".turnsAfterRound";
        List<Integer> roundEntries = requirePresent(entry.turnsAfterRound(), scheduleField);
        List<Integer> rounds = translateEach(roundEntries, scheduleField, (round, roundField) -> round);
        CupSchedule schedule = construct(scheduleField, () -> new CupSchedule(rounds));
        List<CupTurnEntry> turnEntries = requirePresent(entry.closedTurns(), CUP_TURNS_FIELD);
        List<CupTurnResult> turns = toClosedTurns(turnEntries, league);
        Cup cup = construct(CUP_FIELD, () -> new Cup(schedule, turns));
        requireCoherentWithTheClosedRounds(league, closedRounds, cup);
        return cup;
    }

    private List<CupTurnResult> toClosedTurns(List<CupTurnEntry> entries, League league) {
        List<CupTurnResult> turns = new ArrayList<>();
        for (int index = 0; index < entries.size(); index++) {
            String field = CUP_TURNS_FIELD + "[" + index + "]";
            CupTurnEntry listed = entries.get(index);
            CupTurnEntry entry = requirePresent(listed, field);
            CupTurnResult turn = toClosedTurn(entry, index + 1, field, league);
            turns.add(turn);
        }
        return turns;
    }

    private CupTurnResult toClosedTurn(CupTurnEntry entry, int expectedTurn, String field, League league) {
        String turnField = field + ".turn";
        Integer turn = requirePresent(entry.turn(), turnField);
        requireExpectedTurn(turn, expectedTurn, turnField);
        String tiesField = field + ".ties";
        List<CupTieEntry> tieEntries = requirePresent(entry.ties(), tiesField);
        List<CupTie> ties = translateEach(tieEntries, tiesField,
                (tieEntry, tieField) -> toCupTie(tieEntry, tieField, league));
        String byesField = field + ".byes";
        List<String> byeEntries = requirePresent(entry.byes(), byesField);
        List<String> byes = translateEach(byeEntries, byesField,
                (bye, byeField) -> requireTeamOfTheLeague(bye, byeField, league));
        return construct(field, () -> new CupTurnResult(turn, ties, byes));
    }

    private void requireExpectedTurn(int turn, int expectedTurn, String field) {
        if (turn != expectedTurn) {
            String detail = "turn " + turn + " found where turn " + expectedTurn
                    + " was expected, closed cup turns must be consecutive from 1";
            throw errors.inconsistent(field, detail);
        }
    }

    private CupTie toCupTie(CupTieEntry entry, String field, League league) {
        String homeField = field + ".home";
        String listedHome = requirePresent(entry.home(), homeField);
        String home = requireTeamOfTheLeague(listedHome, homeField, league);
        String awayField = field + ".away";
        String listedAway = requirePresent(entry.away(), awayField);
        String away = requireTeamOfTheLeague(listedAway, awayField, league);
        String homeGoalsField = field + ".homeGoals";
        Integer homeGoals = requirePresent(entry.homeGoals(), homeGoalsField);
        String awayGoalsField = field + ".awayGoals";
        Integer awayGoals = requirePresent(entry.awayGoals(), awayGoalsField);
        String homeShootoutField = field + ".homeShootoutGoals";
        Integer homeShootoutGoals = requirePresent(entry.homeShootoutGoals(), homeShootoutField);
        String awayShootoutField = field + ".awayShootoutGoals";
        Integer awayShootoutGoals = requirePresent(entry.awayShootoutGoals(), awayShootoutField);
        String winnerField = field + ".winner";
        String winner = requirePresent(entry.winner(), winnerField);
        requireWinnerAmongTheTeams(winner, home, away, winnerField);
        String decisionField = field + ".decision";
        String decisionText = requirePresent(entry.decision(), decisionField);
        CupDecision decision = toEnum(CupDecision.class, decisionText, decisionField);
        return construct(field, () -> new CupTie(home, away, homeGoals, awayGoals, homeShootoutGoals,
                awayShootoutGoals, winner, decision));
    }

    private void requireWinnerAmongTheTeams(String winner, String home, String away, String field) {
        if (!winner.equals(home) && !winner.equals(away)) {
            String detail = "the winner must be " + home + " or " + away + ", found " + winner;
            throw errors.inconsistent(field, detail);
        }
    }

    private String requireTeamOfTheLeague(String team, String field, League league) {
        LeagueTeam known = construct(field, () -> league.teamNamed(team));
        return known.name();
    }

    private void requireCoherentWithTheClosedRounds(League league, List<List<MatchResult>> closedRounds, Cup cup) {
        Absences noAbsences = Absences.none();
        construct(CUP_FIELD, () -> new Season(league, closedRounds, noAbsences, cup));
    }

    private boolean carriesOnlyClosedRounds(Absences absences, Cup cup) {
        return absences.entries().isEmpty() && !cup.isScheduled();
    }

    private Absences toAbsences(SeasonDocument document, League league) {
        if (!carriesAvailability(document)) {
            return Absences.none();
        }
        List<AbsenceEntry> absenceEntries = requirePresent(document.absences(), ABSENCES_FIELD);
        List<Absences.Entry> entries = translateEach(absenceEntries, ABSENCES_FIELD,
                (entry, field) -> toAbsence(entry, field, league));
        return registryOf(entries, league);
    }

    private Absences.Entry toAbsence(AbsenceEntry entry, String field, League league) {
        String teamField = field + ".team";
        String team = requirePresent(entry.team(), teamField);
        String playerField = field + ".player";
        String player = requirePresent(entry.player(), playerField);
        String causeField = field + ".cause";
        String causeText = requirePresent(entry.cause(), causeField);
        AbsenceCause cause = toEnum(AbsenceCause.class, causeText, causeField);
        String returnRoundField = field + ".returnRound";
        Integer returnRound = requirePresent(entry.returnRound(), returnRoundField);
        Absence absence = new Absence(cause, returnRound);
        PlayerId id = construct(field, () -> league.idOf(team, player));
        return new Absences.Entry(id, absence);
    }

    private Absences registryOf(List<Absences.Entry> entries, League league) {
        Absences registry = Absences.none();
        for (Absences.Entry entry : entries) {
            requireNotRegistered(registry, entry, league);
            registry = registry.with(entry.playerId(), entry.absence());
        }
        return registry;
    }

    private void requireNotRegistered(Absences registry, Absences.Entry entry, League league) {
        if (registry.absenceOf(entry.playerId()).isPresent()) {
            String teamName = league.teamNameOf(entry.playerId()).orElseThrow();
            Player player = league.playerOf(entry.playerId()).orElseThrow();
            String detail = "more than one absence for " + player.name() + " of " + teamName;
            throw errors.inconsistent(ABSENCES_FIELD, detail);
        }
    }

    private Optional<LineupDraft> toUserLineup(SeasonDocument document, League league) {
        LineupEntry entry = document.userLineup();
        if (!carriesAvailability(document) || entry == null) {
            return Optional.empty();
        }
        List<Player> roster = rosterOfTheRememberedLineup(league);
        String formationField = USER_LINEUP_FIELD + ".formation";
        String formationLabel = requirePresent(entry.formation(), formationField);
        Formation formation = toFormation(formationLabel, formationField);
        String lettersField = USER_LINEUP_FIELD + ".letters";
        List<LetterEntry> letterEntries = requirePresent(entry.letters(), lettersField);
        LineupDraft empty = LineupDraft.empty(formation, coachConfig.maximumBenchSize());
        LineupDraft lettered = withLetters(empty, letterEntries, roster, lettersField);
        LineupDraft draft = withRememberedStyle(lettered, entry.style());
        return Optional.of(draft);
    }

    private LineupDraft withRememberedStyle(LineupDraft draft, String styleName) {
        if (styleName == null) {
            return draft;
        }
        PlayStyle style = toEnum(PlayStyle.class, styleName, USER_LINEUP_STYLE_FIELD);
        return draft.withStyle(style);
    }

    private List<Player> rosterOfTheRememberedLineup(League league) {
        if (league.userTeam().isEmpty()) {
            throw errors.inconsistent(USER_LINEUP_FIELD, "a lineup is remembered but the league has no user team");
        }
        return userRosterOf(league);
    }

    private Formation toFormation(String label, String field) {
        return findFormation(label)
                .orElseThrow(() -> errors.inconsistent(field, "the formation is not in the catalog: " + label));
    }

    private Optional<Formation> findFormation(String label) {
        return coachConfig.formations().formations().stream()
                .filter(formation -> formation.label().equals(label))
                .findFirst();
    }

    private LineupDraft withLetters(LineupDraft draft, List<LetterEntry> entries, List<Player> roster,
            String lettersField) {
        LineupDraft updated = draft;
        for (int index = 0; index < entries.size(); index++) {
            String field = lettersField + "[" + index + "]";
            LetterEntry listed = entries.get(index);
            LetterEntry entry = requirePresent(listed, field);
            updated = withLetter(updated, entry, roster, field);
        }
        return updated;
    }

    private LineupDraft withLetter(LineupDraft draft, LetterEntry entry, List<Player> roster, String field) {
        String playerField = field + ".player";
        String playerName = requirePresent(entry.player(), playerField);
        String letterField = field + ".letter";
        String letterName = requirePresent(entry.letter(), letterField);
        Player player = findPlayer(roster, playerName, playerField);
        LineupLetter letter = toEnum(LineupLetter.class, letterName, letterField);
        requireNoLetterYet(draft, player, playerField);
        return construct(field, () -> draft.withLetter(player, letter));
    }

    private Player findPlayer(List<Player> roster, String playerName, String field) {
        return roster.stream()
                .filter(player -> player.name().equals(playerName))
                .findFirst()
                .orElseThrow(() -> errors.inconsistent(field, "unknown player of the user team: " + playerName));
    }

    private void requireNoLetterYet(LineupDraft draft, Player player, String field) {
        if (draft.letterOf(player).isPresent()) {
            throw errors.inconsistent(field, "more than one letter for " + player.name());
        }
    }

    private boolean carriesAvailability(SeasonDocument document) {
        return document.formatVersion() >= SeasonDocument.FIRST_VERSION_WITH_AVAILABILITY;
    }

    private boolean carriesCup(SeasonDocument document) {
        return document.formatVersion() >= SeasonDocument.FIRST_VERSION_WITH_CUP;
    }

    private boolean carriesRatings(SeasonDocument document) {
        return document.formatVersion() >= SeasonDocument.FIRST_VERSION_WITH_RATINGS;
    }

    private boolean carriesManagement(SeasonDocument document) {
        return document.formatVersion() >= SeasonDocument.FIRST_VERSION_WITH_MANAGEMENT;
    }

    private boolean carriesHistory(SeasonDocument document) {
        return document.formatVersion() >= SeasonDocument.FIRST_VERSION_WITH_HISTORY;
    }

    private boolean carriesTallies(SeasonDocument document) {
        return document.formatVersion() >= SeasonDocument.FIRST_VERSION_WITH_TALLIES;
    }

    private boolean carriesEconomy(SeasonDocument document) {
        return document.formatVersion() >= SeasonDocument.FIRST_VERSION_WITH_ECONOMY;
    }

    private boolean carriesClubSizeTrack(SeasonDocument document) {
        return document.formatVersion() >= SeasonDocument.FIRST_VERSION_WITH_CLUB_SIZE_TRACK;
    }

    private boolean carriesMarket(SeasonDocument document) {
        return document.formatVersion() >= SeasonDocument.FIRST_VERSION_WITH_MARKET;
    }

    private boolean carriesHistoryPlayerIds(SeasonDocument document) {
        return document.formatVersion() >= SeasonDocument.FIRST_VERSION_WITH_HISTORY_PLAYER_IDS;
    }

    private boolean carriesHonours(SeasonDocument document) {
        return document.formatVersion() >= SeasonDocument.FIRST_VERSION_WITH_HONOURS;
    }

    private boolean carriesCupResults(SeasonDocument document) {
        return document.formatVersion() >= SeasonDocument.FIRST_VERSION_WITH_CUP_RESULTS;
    }

    private boolean carriesPlayerIds(SeasonDocument document) {
        return document.formatVersion() >= SeasonDocument.FIRST_VERSION_WITH_PLAYER_IDS;
    }

    private boolean carriesTraits(SeasonDocument document) {
        return document.formatVersion() >= SeasonDocument.FIRST_VERSION_WITH_RATINGS;
    }

    private <E extends Enum<E>> E toEnum(Class<E> type, String text, String field) {
        return construct(field, () -> Enum.valueOf(type, text));
    }

    private League toLeague(SeasonDocument document, long seed, List<LeagueGroup> groups) {
        String userTeam = document.userTeam();
        if (!carriesPlayerIds(document)) {
            return construct(LEAGUE_LOCATION, () -> new League(seed, groups, userTeam));
        }
        Integer nextPlayerId = requirePresent(document.nextPlayerId(), NEXT_PLAYER_ID_FIELD);
        return construct(LEAGUE_LOCATION, () -> new League(seed, groups, userTeam, nextPlayerId));
    }

    private Season createSeason(League league, List<List<MatchResult>> closedRounds) {
        return construct(CLOSED_ROUNDS_FIELD, () -> new Season(league, closedRounds));
    }

    private Season createSeasonWithAbsences(League league, List<List<MatchResult>> closedRounds, Absences absences,
            Cup cup) {
        return construct(ABSENCES_FIELD, () -> new Season(league, closedRounds, absences, cup));
    }

    private Season createSeasonWithLineup(League league, List<List<MatchResult>> closedRounds, Absences absences,
            LineupDraft userLineup, Cup cup) {
        return construct(ABSENCES_FIELD, () -> new Season(league, closedRounds, absences, userLineup, cup));
    }

    private <E, T> List<T> translateEach(List<E> entries, String listField, BiFunction<E, String, T> translation) {
        List<T> translated = new ArrayList<>();
        for (int index = 0; index < entries.size(); index++) {
            String field = listField + "[" + index + "]";
            E listed = entries.get(index);
            E entry = requirePresent(listed, field);
            T element = translation.apply(entry, field);
            translated.add(element);
        }
        return translated;
    }

    private <E, R> List<R> translateLeadingRows(List<E> entries, String listField,
            BiFunction<E, String, Optional<R>> translation) {
        List<R> leading = new ArrayList<>();
        boolean unresolvedFound = false;
        for (int index = 0; index < entries.size(); index++) {
            String field = listField + "[" + index + "]";
            E listed = entries.get(index);
            E entry = requirePresent(listed, field);
            Optional<R> row = translation.apply(entry, field);
            unresolvedFound = unresolvedFound || row.isEmpty();
            if (!unresolvedFound) {
                leading.add(row.get());
            }
        }
        return leading;
    }

    private <T> void accept(String location, Consumer<T> recording, T value) {
        try {
            recording.accept(value);
        } catch (IllegalArgumentException | IllegalStateException exception) {
            throw errors.inconsistent(location, exception);
        }
    }

    private <T> T construct(String location, Supplier<T> construction) {
        try {
            return construction.get();
        } catch (IllegalArgumentException | IllegalStateException exception) {
            throw errors.inconsistent(location, exception);
        }
    }

    private <T> T requirePresent(T value, String field) {
        if (value == null) {
            throw errors.missingField(field);
        }
        return value;
    }
}
