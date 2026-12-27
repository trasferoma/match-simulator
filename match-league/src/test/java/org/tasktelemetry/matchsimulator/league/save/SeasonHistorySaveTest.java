package org.tasktelemetry.matchsimulator.league.save;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.ByteArrayInputStream;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.league.RosterSquads;
import org.tasktelemetry.matchsimulator.league.availability.Absences;
import org.tasktelemetry.matchsimulator.league.history.GroupTable;
import org.tasktelemetry.matchsimulator.league.history.SeasonHistory;
import org.tasktelemetry.matchsimulator.league.history.SeasonHonours;
import org.tasktelemetry.matchsimulator.league.history.SeasonRecord;
import org.tasktelemetry.matchsimulator.league.history.UserSeasonOutcome;
import org.tasktelemetry.matchsimulator.league.leaders.SeasonPodiums;
import org.tasktelemetry.matchsimulator.league.model.Cup;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.PlayerId;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.rating.RatingLedger;
import org.tasktelemetry.matchsimulator.league.rating.SeasonPerformance;
import org.tasktelemetry.matchsimulator.league.records.CareerProgress;
import org.tasktelemetry.matchsimulator.league.records.InheritedBalance;
import org.tasktelemetry.matchsimulator.league.transition.CupResultKind;
import org.tasktelemetry.matchsimulator.league.transition.CupSummary;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

class SeasonHistorySaveTest {

    private static final long LEAGUE_SEED = 7L;
    private static final String USER_TEAM = "a1";
    private static final String OTHER_TEAM = "a2";
    private static final int SEASON_NUMBER = 4;
    private static final int VERSION_WITHOUT_HISTORY = 5;
    private static final int VERSION_WITHOUT_PLAYER_IDS_IN_THE_HISTORY = 10;
    private static final int VERSION_WITHOUT_HONOURS = 16;
    private static final int VERSION_WITHOUT_CUP_RESULTS = 17;
    private static final int INHERITED_BALANCE = 1234;
    private static final String HISTORY_FIELD = "history";

    private final JsonMapper json = JsonMapper.builder().build();
    private final SeasonReader reader = new SeasonReader();

    @Test
    void aSeasonWithHistoryIsReadBackEqualWithEveryKindOfCupOutcomeAndTheAbsentOutcome() {
        Season season = seasonWithHistory();

        Season resumed = roundTrip(season);

        assertThat(resumed.history()).isEqualTo(season.history());
        assertThat(resumed.history().records()).hasSize(3);
        assertThat(resumed.history().records().get(0).userOutcome()).isEmpty();
        assertThat(cupKindOf(resumed, 1)).isEqualTo(CupResultKind.ELIMINATED);
        assertThat(cupKindOf(resumed, 2)).isEqualTo(CupResultKind.WINNER);
    }

    @Test
    void anOutcomeWithoutACupIsReadBackEqual() {
        CupSummary noCup = new CupSummary(CupResultKind.NOT_IN_CUP, 0, 0);
        SeasonRecord record = recordWithOutcome(1, noCup);
        Season season = seasonWithRecords(List.of(record));

        Season resumed = roundTrip(season);

        assertThat(resumed.history()).isEqualTo(season.history());
        assertThat(cupKindOf(resumed, 0)).isEqualTo(CupResultKind.NOT_IN_CUP);
    }

    @Test
    void aSeasonWithoutHistoryIsWrittenWithAnEmptyListAndReadBackWithAnEmptyHistory() {
        Season season = new Season(league());

        JsonNode saved = json.readTree(SeasonSaveRoundTripTest.save(season));
        Season resumed = roundTrip(season);

        assertThat(saved.get(HISTORY_FIELD).size()).isZero();
        assertThat(resumed.history()).isEqualTo(SeasonHistory.empty());
    }

    @Test
    void theSavedFileIsTheCurrentVersionAndWritesTheRecordsOldestFirstWithTheOutcomeOnlyWhenThereIsOne() {
        Season season = seasonWithHistory();

        JsonNode saved = json.readTree(SeasonSaveRoundTripTest.save(season));

        assertThat(saved.get("formatVersion").intValue()).isEqualTo(SeasonDocument.FORMAT_VERSION);
        JsonNode records = saved.get(HISTORY_FIELD);
        assertThat(records.size()).isEqualTo(3);
        assertThat(records.get(0).get("seasonNumber").intValue()).isEqualTo(1);
        assertThat(records.get(0).has("outcome")).isFalse();
        JsonNode eliminated = records.get(1).get("outcome");
        assertThat(eliminated.get("division").asString()).isEqualTo("B");
        assertThat(eliminated.get("finalPosition").intValue()).isEqualTo(4);
        assertThat(eliminated.get("cupKind").asString()).isEqualTo("ELIMINATED");
        assertThat(eliminated.get("cupTurn").intValue()).isEqualTo(3);
        assertThat(eliminated.get("cupSurvivorsAtStart").intValue()).isEqualTo(8);
        assertThat(records.get(1).get("ratings").size()).isEqualTo(2);
        assertThat(records.get(2).get("outcome").get("cupKind").asString()).isEqualTo("WINNER");
    }

    @Test
    void aVersionFiveFileIsReadWithAnEmptyHistoryAndRewrittenAsTheCurrentVersion() {
        ObjectNode save = versionFiveSaveOf(seasonWithHistory());
        Season resumed = reader.read(new ByteArrayInputStream(json.writeValueAsBytes(save)));

        JsonNode rewritten = json.readTree(SeasonSaveRoundTripTest.save(resumed));

        assertThat(resumed.history()).isEqualTo(SeasonHistory.empty());
        assertThat(rewritten.get("formatVersion").intValue()).isEqualTo(SeasonDocument.FORMAT_VERSION);
        assertThat(rewritten.get(HISTORY_FIELD).size()).isZero();
    }

    @Test
    void aVersionFiveFileIgnoresAHistoryFieldItCouldNotHaveWritten() {
        ObjectNode save = (ObjectNode) json.readTree(SeasonSaveRoundTripTest.save(seasonWithHistory()));
        save.put("formatVersion", VERSION_WITHOUT_HISTORY);

        Season resumed = reader.read(new ByteArrayInputStream(json.writeValueAsBytes(save)));

        assertThat(resumed.history()).isEqualTo(SeasonHistory.empty());
    }

    @Test
    void aCurrentVersionFileWithoutTheHistoryIsRefusedNamingTheField() {
        InvalidSaveFileException exception = refusedAfter(save -> save.remove(HISTORY_FIELD));

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.MISSING_FIELD);
        assertThat(exception.getMessage()).contains(HISTORY_FIELD);
    }

    @Test
    void aRecordWithoutTheRatingsListIsRefusedNamingThePoint() {
        InvalidSaveFileException exception = refusedAfter(save -> record(save, 0).remove("ratings"));

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.MISSING_FIELD);
        assertThat(exception.getMessage()).contains("history[0].ratings");
    }

    @Test
    void aRecordOfTheSeasonThatCarriesTheHistoryIsRefusedNamingThePoint() {
        InvalidSaveFileException exception = refusedAfter(save -> record(save, 1).put("seasonNumber", SEASON_NUMBER));

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.INCONSISTENT_CONTENT);
        assertThat(exception.getMessage()).contains("history[1].seasonNumber");
    }

    @Test
    void recordsThatDoNotGrowInSeasonNumberAreRefusedNamingTheHistory() {
        InvalidSaveFileException exception = refusedAfter(save -> record(save, 1).put("seasonNumber", 1));

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.INCONSISTENT_CONTENT);
        assertThat(exception.getMessage()).contains(HISTORY_FIELD);
    }

    @Test
    void aRatingOfATeamThatDoesNotExistIsRefusedNamingThePoint() {
        InvalidSaveFileException exception = refusedAfter(save -> rating(save, 1, 0).put("team", "zz"));

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.INCONSISTENT_CONTENT);
        assertThat(exception.getMessage()).contains("history[1].ratings[0].team").contains("zz");
    }

    @Test
    void twoRatingsOfTheSamePlayerInTheSameRecordAreRefusedNamingThePoint() {
        InvalidSaveFileException exception = refusedAfter(this::repeatTheFirstRatingOfTheSecondRecord);

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.INCONSISTENT_CONTENT);
        assertThat(exception.getMessage()).contains("history[1].ratings");
    }

    @Test
    void anOutcomeWithAnEmptyDivisionIsRefusedNamingThePoint() {
        InvalidSaveFileException exception = refusedAfter(save -> outcome(save, 1).put("division", ""));

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.INCONSISTENT_CONTENT);
        assertThat(exception.getMessage()).contains("history[1].outcome");
    }

    @Test
    void anOutcomeWithAPositionBelowOneIsRefusedNamingThePoint() {
        InvalidSaveFileException exception = refusedAfter(save -> outcome(save, 1).put("finalPosition", 0));

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.INCONSISTENT_CONTENT);
        assertThat(exception.getMessage()).contains("history[1].outcome");
    }

    @Test
    void anUnknownKindOfCupResultIsRefusedNamingThePoint() {
        InvalidSaveFileException exception = refusedAfter(save -> outcome(save, 1).put("cupKind", "NOT_A_KIND"));

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.INCONSISTENT_CONTENT);
        assertThat(exception.getMessage()).contains("history[1].outcome.cupKind");
    }

    @Test
    void anOutcomeInAFileWithoutAUserTeamIsRefusedNamingThePoint() {
        InvalidSaveFileException exception = refusedAfter(this::withoutTheUserTeam);

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.INCONSISTENT_CONTENT);
        assertThat(exception.getMessage()).contains("history[1].outcome");
    }

    @Test
    void aPlayerNoLongerInTheRosterIsDiscardedFromTheArchivedRatings() {
        League league = league();
        PlayerId inTheRoster = idOfUserForward(league);
        PlayerId retired = PlayerId.of(league.nextPlayerId() + 1);
        Map<PlayerId, SeasonPerformance> performances = new LinkedHashMap<>();
        performances.put(inTheRoster, performance());
        performances.put(retired, performance());
        SeasonRecord record = new SeasonRecord(1, RatingLedger.of(performances), Optional.empty());
        Season season = seasonWithRecords(List.of(record));

        Season resumed = roundTrip(season);

        SeasonRecord resumedRecord = resumed.history().records().getFirst();
        assertThat(resumedRecord.ratings().entries()).containsOnlyKeys(inTheRoster);
    }

    @Test
    void theArchivedRatingsCarryThePlayerIdAndAVersionTenFileIsOpenedByTeamAndName() {
        Season season = seasonWithHistory();
        ObjectNode saved = (ObjectNode) json.readTree(SeasonSaveRoundTripTest.save(season));
        assertThat(rating(saved, 1, 0).get("playerId").intValue()).isPositive();
        saved.put("formatVersion", VERSION_WITHOUT_PLAYER_IDS_IN_THE_HISTORY);

        Season resumed = reader.read(new ByteArrayInputStream(json.writeValueAsBytes(saved)));

        assertThat(resumed.history()).isEqualTo(season.history());
    }

    @Test
    void aRatingOfTheCurrentVersionWithoutThePlayerIdIsRefusedNamingThePoint() {
        InvalidSaveFileException exception = refusedAfter(save -> rating(save, 1, 0).remove("playerId"));

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.MISSING_FIELD);
        assertThat(exception.getMessage()).contains("history[1].ratings[0].playerId");
    }

    @Test
    void aRatingWhoseNameIsNotTheOneOfThePlayerWithThatIdIsDiscarded() {
        ObjectNode save = (ObjectNode) json.readTree(SeasonSaveRoundTripTest.save(seasonWithHistory()));
        rating(save, 1, 0).put("player", "Nobody");

        Season resumed = reader.read(new ByteArrayInputStream(json.writeValueAsBytes(save)));

        assertThat(resumed.history().records().get(1).ratings().entries()).hasSize(1);
    }

    @Test
    void theFinalTablesAndTheCupResultsAreReadBackEqual() {
        Season season = seasonWithHonours();

        Season resumed = roundTrip(season);

        assertThat(resumed.history()).isEqualTo(season.history());
    }

    @Test
    void aVersionSixteenFileIsReadWithAnArchiveWithoutFinalTables() {
        ObjectNode save = (ObjectNode) json.readTree(SeasonSaveRoundTripTest.save(seasonWithHonours()));
        save.put("formatVersion", VERSION_WITHOUT_HONOURS);
        record(save, 0).remove("honours");

        Season resumed = reader.read(new ByteArrayInputStream(json.writeValueAsBytes(save)));

        assertThat(resumed.history().records()).extracting(SeasonRecord::honours)
                .containsExactly(SeasonHonours.none());
    }

    @Test
    void aVersionSeventeenFileIsReadWithTheCupWinnerAsTheOnlyKnownCupResult() {
        ObjectNode save = (ObjectNode) json.readTree(SeasonSaveRoundTripTest.save(seasonWithHonours()));
        save.put("formatVersion", VERSION_WITHOUT_CUP_RESULTS);
        ((ObjectNode) record(save, 0).get("honours")).remove("cupResults");

        Season resumed = reader.read(new ByteArrayInputStream(json.writeValueAsBytes(save)));

        SeasonHonours honours = resumed.history().records().getFirst().honours();
        assertThat(honours.cupResultOf(OTHER_TEAM)).map(CupSummary::kind).contains(CupResultKind.WINNER);
        assertThat(honours.cupResultOf(USER_TEAM)).isEmpty();
    }

    @Test
    void anUnknownTeamInAFinalTableIsRefusedNamingThePoint() {
        ObjectNode save = (ObjectNode) json.readTree(SeasonSaveRoundTripTest.save(seasonWithHonours()));
        ArrayNode teams = (ArrayNode) record(save, 0).get("honours").get("tables").get(0).get("teams");
        teams.set(0, "zz");
        byte[] content = json.writeValueAsBytes(save);

        assertThatThrownBy(() -> reader.read(new ByteArrayInputStream(content)))
                .isInstanceOf(InvalidSaveFileException.class)
                .hasMessageContaining("history[0].honours.tables[0].teams[0]");
    }

    @Test
    void theInheritedBalanceIsReadBackEqual() {
        Season season = seasonTakenOver();

        Season resumed = roundTrip(season);

        assertThat(resumed.careerProgress()).isEqualTo(season.careerProgress());
    }

    @Test
    void aCareerWithoutAnInheritedBalanceIsReadBackWithoutOne() {
        Season season = new Season(league());
        CareerProgress pending = CareerProgress.awaitingBackfill(true);
        season.recordCareerProgress(pending);

        Season resumed = roundTrip(season);

        assertThat(resumed.careerProgress()).isEqualTo(season.careerProgress());
    }

    @Test
    void aVersionSixteenFileIsReadWithoutAnInheritedBalance() {
        ObjectNode save = (ObjectNode) json.readTree(SeasonSaveRoundTripTest.save(seasonTakenOver()));
        save.put("formatVersion", VERSION_WITHOUT_HONOURS);
        ((ObjectNode) save.get("careerProgress")).remove("inheritedBalance");

        Season resumed = reader.read(new ByteArrayInputStream(json.writeValueAsBytes(save)));

        assertThat(resumed.careerProgress().inheritedBalance()).isEqualTo(InheritedBalance.none());
    }

    private Season seasonWithHonours() {
        GroupTable table = new GroupTable("A", 1, List.of("a3", USER_TEAM, "a4", OTHER_TEAM));
        Map<String, CupSummary> cupResults = Map.of(
                OTHER_TEAM, new CupSummary(CupResultKind.WINNER, 0, 0),
                USER_TEAM, new CupSummary(CupResultKind.ELIMINATED, 2, 2));
        SeasonHonours honours = new SeasonHonours(List.of(table), Optional.of(OTHER_TEAM), cupResults);
        SeasonRecord record = new SeasonRecord(1, RatingLedger.EMPTY, Optional.empty(), SeasonPodiums.none(),
                honours);
        return seasonWithRecords(List.of(record));
    }

    private Season seasonTakenOver() {
        Season season = new Season(league());
        CareerProgress takenOver = CareerProgress.takenOver(INHERITED_BALANCE, List.of());
        season.recordCareerProgress(takenOver);
        return season;
    }

    private Season seasonWithHistory() {
        CupSummary eliminated = new CupSummary(CupResultKind.ELIMINATED, 3, 8);
        CupSummary winner = new CupSummary(CupResultKind.WINNER, 5, 2);
        RatingLedger userForwardOnly = ratingsOf(idOfUserForward(league()));
        SeasonRecord first = new SeasonRecord(1, userForwardOnly, Optional.empty());
        RatingLedger mixed = mixedRatings();
        UserSeasonOutcome fourthPlace = outcome(4, eliminated);
        SeasonRecord second = new SeasonRecord(2, mixed, Optional.of(fourthPlace));
        SeasonRecord third = recordWithOutcome(3, winner);
        return seasonWithRecords(List.of(first, second, third));
    }

    private Season seasonWithRecords(List<SeasonRecord> records) {
        Season season = new Season(league(), List.of(), Absences.none(), Cup.none(), SEASON_NUMBER,
                RatingLedger.EMPTY);
        SeasonHistory history = SeasonHistory.of(records);
        season.recordHistory(history);
        return season;
    }

    private SeasonRecord recordWithOutcome(int seasonNumber, CupSummary cup) {
        UserSeasonOutcome outcome = outcome(1, cup);
        return new SeasonRecord(seasonNumber, RatingLedger.EMPTY, Optional.of(outcome));
    }

    private UserSeasonOutcome outcome(int position, CupSummary cup) {
        return new UserSeasonOutcome("B", position, cup);
    }

    private RatingLedger mixedRatings() {
        League league = league();
        Player otherTeamPlayer = RosterSquads.player(league.teamNamed(OTHER_TEAM).squad(), Role.DEFENDER, 1);
        Map<PlayerId, SeasonPerformance> performances = new LinkedHashMap<>();
        performances.put(idOfUserForward(league), performance());
        performances.put(league.idOf(OTHER_TEAM, otherTeamPlayer.name()), performance());
        return RatingLedger.of(performances);
    }

    private PlayerId idOfUserForward(League league) {
        Player inTheRoster = RosterSquads.player(league.teamNamed(USER_TEAM).squad(), Role.FORWARD, 1);
        return league.idOf(USER_TEAM, inTheRoster.name());
    }

    private RatingLedger ratingsOf(PlayerId player) {
        Map<PlayerId, SeasonPerformance> performances = new LinkedHashMap<>();
        performances.put(player, performance());
        return RatingLedger.of(performances);
    }

    private SeasonPerformance performance() {
        return new SeasonPerformance(12, 1080, 1080L * 64);
    }

    private League league() {
        LeagueGroup group = RosterSquads.groupOfFour("A", 1, USER_TEAM, OTHER_TEAM, "a3", "a4");
        return new League(LEAGUE_SEED, List.of(group), USER_TEAM);
    }

    private CupResultKind cupKindOf(Season season, int recordIndex) {
        SeasonRecord record = season.history().records().get(recordIndex);
        UserSeasonOutcome outcome = record.userOutcome().orElseThrow();
        return outcome.cup().kind();
    }

    private Season roundTrip(Season season) {
        byte[] saved = SeasonSaveRoundTripTest.save(season);
        return reader.read(new ByteArrayInputStream(saved));
    }

    private ObjectNode versionFiveSaveOf(Season season) {
        ObjectNode save = (ObjectNode) json.readTree(SeasonSaveRoundTripTest.save(season));
        save.put("formatVersion", VERSION_WITHOUT_HISTORY);
        save.remove(HISTORY_FIELD);
        return save;
    }

    private void repeatTheFirstRatingOfTheSecondRecord(ObjectNode save) {
        ArrayNode ratings = (ArrayNode) record(save, 1).get("ratings");
        ratings.add(rating(save, 1, 0).deepCopy());
    }

    private void withoutTheUserTeam(ObjectNode save) {
        save.remove("userTeam");
        save.remove("managementApproval");
    }

    private InvalidSaveFileException refusedAfter(Consumer<ObjectNode> edit) {
        byte[] saved = SeasonSaveRoundTripTest.save(seasonWithHistory());
        ObjectNode save = (ObjectNode) json.readTree(saved);
        edit.accept(save);
        byte[] content = json.writeValueAsBytes(save);
        return (InvalidSaveFileException) assertThatThrownBy(() -> reader.read(new ByteArrayInputStream(content)))
                .isInstanceOf(InvalidSaveFileException.class)
                .actual();
    }

    private ObjectNode record(ObjectNode save, int index) {
        return (ObjectNode) save.get(HISTORY_FIELD).get(index);
    }

    private ObjectNode rating(ObjectNode save, int recordIndex, int ratingIndex) {
        return (ObjectNode) record(save, recordIndex).get("ratings").get(ratingIndex);
    }

    private ObjectNode outcome(ObjectNode save, int recordIndex) {
        return (ObjectNode) record(save, recordIndex).get("outcome");
    }
}
