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
import org.tasktelemetry.matchsimulator.league.history.SeasonHistory;
import org.tasktelemetry.matchsimulator.league.history.SeasonRecord;
import org.tasktelemetry.matchsimulator.league.leaders.GoalkeeperRow;
import org.tasktelemetry.matchsimulator.league.leaders.GoalkeepersRanker;
import org.tasktelemetry.matchsimulator.league.leaders.GroupPodium;
import org.tasktelemetry.matchsimulator.league.leaders.LeadersProfile;
import org.tasktelemetry.matchsimulator.league.leaders.PodiumSelector;
import org.tasktelemetry.matchsimulator.league.leaders.SeasonPodiums;
import org.tasktelemetry.matchsimulator.league.management.ApprovalChange;
import org.tasktelemetry.matchsimulator.league.management.ApprovalReason;
import org.tasktelemetry.matchsimulator.league.management.ManagementApproval;
import org.tasktelemetry.matchsimulator.league.management.ManagementProfile;
import org.tasktelemetry.matchsimulator.league.model.Cup;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.PlayerId;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.rating.PlayerKey;
import org.tasktelemetry.matchsimulator.league.rating.RatingLedger;
import org.tasktelemetry.matchsimulator.league.tally.SeasonTally;
import org.tasktelemetry.matchsimulator.league.tally.TallyLedger;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

class SeasonTalliesSaveTest {

    private static final long LEAGUE_SEED = 7L;
    private static final String USER_TEAM = "a1";
    private static final String OTHER_TEAM = "a2";
    private static final String FOREIGN_TEAM = "b1";
    private static final String RETIRED_PLAYER = "Ritirato Lontano";
    private static final int SEASON_NUMBER = 4;
    private static final int CLOSED_ROUNDS_OF_THE_RECORD = 5;
    private static final int ROUNDS_AT_HALF_SEASON = 3;
    private static final int VERSION_WITHOUT_TALLIES = 6;
    private static final int UNKNOWN_FUTURE_VERSION = SeasonDocument.FORMAT_VERSION + 1;
    private static final int ABSURD_GOALS_CONCEDED = 1_000_000;
    private static final String TALLIES_FIELD = "tallies";
    private static final String HISTORY_FIELD = "history";
    private static final String PODIUMS_FIELD = "podiums";
    private static final String PODIUM_PATH = "history[0].podiums[0]";
    private static final String SCORER_PATH = PODIUM_PATH + ".scorers[0]";
    private static final String GOALKEEPER_PATH = PODIUM_PATH + ".goalkeepers[0]";

    private final JsonMapper json = JsonMapper.builder().build();
    private final SeasonReader reader = new SeasonReader();
    private final League league = league();

    @Test
    void aSeasonInTheMiddleIsReadBackWithTheSameTallies() {
        League generated = SeasonSaveRoundTripTest.generatedLeagueWithUserTeam();
        Season season = SeasonSaveRoundTripTest.seasonWithClosedRounds(generated, ROUNDS_AT_HALF_SEASON);
        season.recordTallies(generatedLeagueLedger(generated));

        Season resumed = roundTrip(season);

        assertThat(resumed.tallies()).isEqualTo(season.tallies());
        assertThat(resumed.tallies().entries()).hasSize(3);
    }

    @Test
    void aSeasonThatIsOverIsReadBackWithTheSameTallies() {
        League generated = SeasonSaveRoundTripTest.generatedLeagueWithUserTeam();
        int roundCount = generated.groups().get(0).calendar().roundCount();
        Season season = SeasonSaveRoundTripTest.seasonWithClosedRounds(generated, roundCount);
        season.recordTallies(generatedLeagueLedger(generated));

        Season resumed = roundTrip(season);

        assertThat(resumed.isOver()).isTrue();
        assertThat(resumed.tallies()).isEqualTo(season.tallies());
    }

    @Test
    void aSeasonWithoutTalliesIsWrittenWithAnEmptyListAndReadBackWithAnEmptyLedger() {
        Season season = new Season(league);

        JsonNode saved = json.readTree(SeasonSaveRoundTripTest.save(season));
        Season resumed = roundTrip(season);

        assertThat(saved.get(TALLIES_FIELD).size()).isZero();
        assertThat(resumed.tallies()).isEqualTo(TallyLedger.EMPTY);
    }

    @Test
    void theTalliesAreWrittenWithTheSevenFieldsOfEveryPlayerIncludingGoalsConcededWithoutGoalkeeperMinutes() {
        Season season = seasonWithTalliesAndPodiums();

        JsonNode saved = json.readTree(SeasonSaveRoundTripTest.save(season));
        Season resumed = roundTrip(season);

        JsonNode first = saved.get(TALLIES_FIELD).get(0);
        assertThat(first.propertyNames()).containsExactlyInAnyOrder("team", "player", "matches", "minutes", "goals",
                "goalkeeperMinutes", "goalsConceded");
        assertThat(saved.get(TALLIES_FIELD).size()).isEqualTo(season.tallies().entries().size());
        PlayerId defender = idOf(OTHER_TEAM, Role.DEFENDER, 1);
        assertThat(resumed.tallies().tallyOf(defender)).contains(new SeasonTally(1, 30, 0, 0, 1));
    }

    @Test
    void theSavedFileIsTheCurrentVersionAndAFormatVersionAboveItIsRefusedAsUnknown() {
        Season season = seasonWithTalliesAndPodiums();

        JsonNode saved = json.readTree(SeasonSaveRoundTripTest.save(season));
        InvalidSaveFileException exception = refusedAfter(save -> save.put("formatVersion", UNKNOWN_FUTURE_VERSION));

        assertThat(saved.get("formatVersion").intValue()).isEqualTo(SeasonDocument.FORMAT_VERSION);
        assertThat(exception.problem()).isEqualTo(SaveFileProblem.UNKNOWN_VERSION);
        assertThat(exception.getMessage()).contains("versione " + UNKNOWN_FUTURE_VERSION);
    }

    @Test
    void theHistoryWithThePodiumsOfTheSelectorIsReadBackEqual() {
        Season season = seasonWithTalliesAndPodiums();

        Season resumed = roundTrip(season);

        assertThat(resumed.history()).isEqualTo(season.history());
        SeasonPodiums podiums = resumed.history().records().get(0).podiums();
        assertThat(podiums.groups()).hasSize(2);
        assertThat(podiums.groups().get(0).scorers()).hasSize(3);
        assertThat(podiums.groups().get(0).goalkeepers()).hasSize(2);
    }

    @Test
    void theConcededRateIsNotSavedAndIsRecomputedWithTheFormulaOfTheClassifier() {
        Season season = seasonWithTalliesAndPodiums();

        JsonNode saved = json.readTree(SeasonSaveRoundTripTest.save(season));
        Season resumed = roundTrip(season);

        JsonNode savedRow = saved.get(HISTORY_FIELD).get(0).get(PODIUMS_FIELD).get(0).get("goalkeepers").get(0);
        assertThat(savedRow.has("concededPer90Hundredths")).isFalse();
        GroupPodium podium = resumed.history().records().get(0).podiums().groups().get(0);
        GoalkeeperRow first = podium.goalkeepers().get(0);
        assertThat(first.concededPer90Hundredths())
                .isEqualTo(GoalkeeperRow.concededPer90Hundredths(first.goalsConceded(), first.goalkeeperMinutes()));
        List<GoalkeeperRow> ranked = new GoalkeepersRanker(LeadersProfile.defaults())
                .rank(season.tallies(), league.groups().get(0), CLOSED_ROUNDS_OF_THE_RECORD);
        assertThat(podium.goalkeepers()).isEqualTo(ranked);
    }

    @Test
    void aPodiumPlayerOfATeamThatNowSitsInAnotherGroupIsReadWithoutErrors() {
        Season season = seasonWithTalliesAndPodiums();
        PlayerKey relegated = keyOf(FOREIGN_TEAM, Role.FORWARD, 1);
        ObjectNode save = saveOf(season);

        scorer(save, 0).put("team", relegated.teamName());
        scorer(save, 0).put("player", relegated.playerName());
        scorer(save, 0).put("playerId", idOf(FOREIGN_TEAM, Role.FORWARD, 1).value());
        Season resumed = reader.read(new ByteArrayInputStream(json.writeValueAsBytes(save)));

        GroupPodium podium = resumed.history().records().get(0).podiums().groups().get(0);
        assertThat(podium.scorers().get(0).player()).isEqualTo(relegated);
    }

    @Test
    void aPodiumPlayerNoLongerInTheRosterCutsThePodiumFromThatRow() {
        ObjectNode save = saveOf(seasonWithTalliesAndPodiums());

        scorer(save, 0).put("player", RETIRED_PLAYER);
        Season resumed = reader.read(new ByteArrayInputStream(json.writeValueAsBytes(save)));

        GroupPodium podium = resumed.history().records().get(0).podiums().groups().get(0);
        assertThat(podium.scorers()).isEmpty();
    }

    @Test
    void aVersionSixFileIsReadWithAnEmptyLedgerAndAHistoryWithoutPodiumsAndRewrittenAsTheCurrentVersion() {
        ObjectNode save = versionSixSaveOf(seasonWithTalliesAndPodiums());

        Season resumed = reader.read(new ByteArrayInputStream(json.writeValueAsBytes(save)));
        JsonNode rewritten = json.readTree(SeasonSaveRoundTripTest.save(resumed));

        assertThat(resumed.tallies()).isEqualTo(TallyLedger.EMPTY);
        assertThat(resumed.history().records()).hasSize(1);
        assertThat(resumed.history().records().get(0).podiums()).isEqualTo(SeasonPodiums.none());
        assertThat(rewritten.get("formatVersion").intValue()).isEqualTo(SeasonDocument.FORMAT_VERSION);
        assertThat(rewritten.get(TALLIES_FIELD).size()).isZero();
        assertThat(rewritten.get(HISTORY_FIELD).get(0).get(PODIUMS_FIELD).size()).isZero();
    }

    @Test
    void aVersionSixFileIgnoresTheTalliesAndThePodiumsItCouldNotHaveWritten() {
        ObjectNode save = saveOf(seasonWithTalliesAndPodiums());
        save.put("formatVersion", VERSION_WITHOUT_TALLIES);

        Season resumed = reader.read(new ByteArrayInputStream(json.writeValueAsBytes(save)));

        assertThat(resumed.tallies()).isEqualTo(TallyLedger.EMPTY);
        assertThat(resumed.history().records().get(0).podiums()).isEqualTo(SeasonPodiums.none());
    }

    @Test
    void theFourLeadersReasonsAreWrittenByNameAndReadBack() {
        Season season = seasonWithTalliesAndPodiums();
        ApprovalChange scorersWinner = new ApprovalChange(ApprovalReason.SCORERS_WINNER, 10, List.of("Rossi", "9"));
        ApprovalChange scorersPodium = new ApprovalChange(ApprovalReason.SCORERS_PODIUM, 5, List.of("Bianchi", "3"));
        ApprovalChange goalkeepersWinner = new ApprovalChange(ApprovalReason.GOALKEEPERS_WINNER, 10,
                List.of("Verdi", "0,40"));
        ApprovalChange goalkeepersPodium = new ApprovalChange(ApprovalReason.GOALKEEPERS_PODIUM, 5,
                List.of("Neri", "0,90"));
        ManagementProfile profile = ManagementProfile.defaults();
        List<ApprovalChange> changes = List.of(scorersWinner, scorersPodium, goalkeepersWinner, goalkeepersPodium);
        season.recordManagementApproval(ManagementApproval.opening().applying(changes, profile));

        JsonNode saved = json.readTree(SeasonSaveRoundTripTest.save(season));
        Season resumed = roundTrip(season);

        JsonNode lastClosing = saved.get("managementApproval").get("lastClosingChanges");
        assertThat(lastClosing.get(0).get("reason").asString()).isEqualTo("SCORERS_WINNER");
        assertThat(lastClosing.get(3).get("reason").asString()).isEqualTo("GOALKEEPERS_PODIUM");
        assertThat(resumed.managementApproval().lastClosingChanges()).containsExactlyElementsOf(changes);
    }

    @Test
    void anUnknownApprovalReasonIsRefusedNamingThePoint() {
        Season season = seasonWithApproval();
        InvalidSaveFileException exception = refusedAfter(season,
                save -> lastClosingChange(save, 0).put("reason", "SCORERS_LOSER"));

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.INCONSISTENT_CONTENT);
        assertThat(exception.getMessage()).contains("managementApproval.lastClosingChanges[0].reason");
    }

    @Test
    void aCurrentVersionFileWithoutTheTalliesIsRefusedNamingTheField() {
        InvalidSaveFileException exception = refusedAfter(save -> save.remove(TALLIES_FIELD));

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.MISSING_FIELD);
        assertThat(exception.getMessage()).contains(TALLIES_FIELD);
    }

    @Test
    void aRecordWithoutThePodiumsIsRefusedNamingThePoint() {
        InvalidSaveFileException exception = refusedAfter(save -> record(save).remove(PODIUMS_FIELD));

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.MISSING_FIELD);
        assertThat(exception.getMessage()).contains("history[0].podiums");
    }

    @Test
    void aTallyOfATeamThatDoesNotExistIsRefusedNamingThePoint() {
        InvalidSaveFileException exception = refusedAfter(save -> tally(save, 0).put("team", "zz"));

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.INCONSISTENT_CONTENT);
        assertThat(exception.getMessage()).contains("tallies[0].team").contains("zz");
    }

    @Test
    void aTallyOfAPlayerOutsideTheRosterIsRefusedNamingThePoint() {
        InvalidSaveFileException exception = refusedAfter(save -> tally(save, 0).put("player", RETIRED_PLAYER));

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.INCONSISTENT_CONTENT);
        assertThat(exception.getMessage()).contains("tallies[0].player").contains(RETIRED_PLAYER);
    }

    @Test
    void twoTalliesOfTheSamePlayerAreRefusedNamingTheList() {
        InvalidSaveFileException exception = refusedAfter(this::repeatTheFirstTally);

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.INCONSISTENT_CONTENT);
        assertThat(exception.getMessage()).contains(TALLIES_FIELD).contains("more than one tally");
    }

    @Test
    void aNegativeValueInATallyIsRefusedNamingThePoint() {
        InvalidSaveFileException exception = refusedAfter(save -> tally(save, 0).put("goals", -1));

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.INCONSISTENT_CONTENT);
        assertThat(exception.getMessage()).contains("tallies[0]");
    }

    @Test
    void goalkeeperMinutesAboveTheMinutesOfATallyAreRefusedNamingThePoint() {
        InvalidSaveFileException exception = refusedAfter(save -> tally(save, 0).put("goalkeeperMinutes", 100000));

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.INCONSISTENT_CONTENT);
        assertThat(exception.getMessage()).contains("tallies[0]");
    }

    @Test
    void aTallyWithoutMatchesIsRefusedNamingThePoint() {
        InvalidSaveFileException exception = refusedAfter(save -> tally(save, 0).put("matches", 0));

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.INCONSISTENT_CONTENT);
        assertThat(exception.getMessage()).contains("tallies[0]");
    }

    @Test
    void aTallyWithAMissingValueIsRefusedNamingThePoint() {
        InvalidSaveFileException exception = refusedAfter(save -> tally(save, 0).remove("goalsConceded"));

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.MISSING_FIELD);
        assertThat(exception.getMessage()).contains("tallies[0].goalsConceded");
    }

    @Test
    void aPodiumWithFourPlacesIsRefusedNamingThePodium() {
        InvalidSaveFileException exception = refusedAfter(this::addAFourthScorer);

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.INCONSISTENT_CONTENT);
        assertThat(exception.getMessage()).contains(PODIUM_PATH);
    }

    @Test
    void positionsThatAreNotConsecutiveFromOneAreRefusedNamingThePodium() {
        InvalidSaveFileException exception = refusedAfter(save -> scorer(save, 1).put("position", 3));

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.INCONSISTENT_CONTENT);
        assertThat(exception.getMessage()).contains(PODIUM_PATH);
    }

    @Test
    void aPlayerRepeatedInThePodiumIsRefusedNamingTheList() {
        InvalidSaveFileException exception = refusedAfter(this::repeatTheFirstScorerInTheSecondPlace);

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.INCONSISTENT_CONTENT);
        assertThat(exception.getMessage()).contains(PODIUM_PATH + ".scorers").contains("more than one scorer");
    }

    @Test
    void aScorerRowWithZeroGoalsIsRefusedNamingThePoint() {
        InvalidSaveFileException exception = refusedAfter(save -> scorer(save, 0).put("goals", 0));

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.INCONSISTENT_CONTENT);
        assertThat(exception.getMessage()).contains(SCORER_PATH + ".goals");
    }

    @Test
    void aScorerRowWithZeroMatchesIsRefusedNamingThePoint() {
        InvalidSaveFileException exception = refusedAfter(save -> scorer(save, 0).put("matches", 0));

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.INCONSISTENT_CONTENT);
        assertThat(exception.getMessage()).contains(SCORER_PATH + ".matches");
    }

    @Test
    void aScorerRowOfATeamThatDoesNotExistIsRefusedNamingThePoint() {
        InvalidSaveFileException exception = refusedAfter(save -> scorer(save, 0).put("team", "zz"));

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.INCONSISTENT_CONTENT);
        assertThat(exception.getMessage()).contains(SCORER_PATH + ".team").contains("zz");
    }

    @Test
    void aScorerRowWithANegativeValueIsRefusedNamingThePoint() {
        InvalidSaveFileException exception = refusedAfter(save -> scorer(save, 0).put("minutes", -1));

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.INCONSISTENT_CONTENT);
        assertThat(exception.getMessage()).contains(SCORER_PATH);
    }

    @Test
    void aGoalkeeperRowWithZeroGoalkeeperMinutesIsRefusedNamingThePoint() {
        InvalidSaveFileException exception = refusedAfter(save -> goalkeeper(save, 0).put("goalkeeperMinutes", 0));

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.INCONSISTENT_CONTENT);
        assertThat(exception.getMessage()).contains(GOALKEEPER_PATH + ".goalkeeperMinutes");
    }

    @Test
    void aGoalkeeperRowWithZeroMatchesIsRefusedNamingThePoint() {
        InvalidSaveFileException exception = refusedAfter(save -> goalkeeper(save, 0).put("matches", 0));

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.INCONSISTENT_CONTENT);
        assertThat(exception.getMessage()).contains(GOALKEEPER_PATH + ".matches");
    }

    @Test
    void aGoalkeeperRowWithNegativeGoalsConcededIsRefusedNamingThePoint() {
        InvalidSaveFileException exception = refusedAfter(save -> goalkeeper(save, 0).put("goalsConceded", -1));

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.INCONSISTENT_CONTENT);
        assertThat(exception.getMessage()).contains(GOALKEEPER_PATH);
    }

    @Test
    void aGoalkeeperRowWithAnImpossibleNumberOfGoalsConcededIsRefusedNamingThePoint() {
        InvalidSaveFileException exception = refusedAfter(save -> {
            goalkeeper(save, 0).put("goalkeeperMinutes", 1);
            goalkeeper(save, 0).put("goalsConceded", ABSURD_GOALS_CONCEDED);
        });

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.INCONSISTENT_CONTENT);
        assertThat(exception.getMessage()).contains(GOALKEEPER_PATH + ".goalsConceded");
    }

    @Test
    void aGoalkeeperRowOfATeamThatDoesNotExistIsRefusedNamingThePoint() {
        InvalidSaveFileException exception = refusedAfter(save -> goalkeeper(save, 0).put("team", "zz"));

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.INCONSISTENT_CONTENT);
        assertThat(exception.getMessage()).contains(GOALKEEPER_PATH + ".team").contains("zz");
    }

    @Test
    void aPodiumWithAMissingValueIsRefusedNamingThePoint() {
        InvalidSaveFileException exception = refusedAfter(save -> podium(save, 0).remove("goalkeepers"));

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.MISSING_FIELD);
        assertThat(exception.getMessage()).contains(PODIUM_PATH + ".goalkeepers");
    }

    @Test
    void twoPodiumsOfTheSameGroupAreRefusedNamingThePodiums() {
        InvalidSaveFileException exception = refusedAfter(save -> podium(save, 1).put("division", "A"));

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.INCONSISTENT_CONTENT);
        assertThat(exception.getMessage()).contains("history[0].podiums");
    }

    private Season seasonWithTalliesAndPodiums() {
        Season season = new Season(league, List.of(), Absences.none(), Cup.none(), SEASON_NUMBER,
                RatingLedger.EMPTY);
        TallyLedger ledger = handMadeLedger();
        season.recordTallies(ledger);
        SeasonPodiums podiums = PodiumSelector.standard().select(league, ledger, CLOSED_ROUNDS_OF_THE_RECORD);
        SeasonRecord record = new SeasonRecord(1, RatingLedger.EMPTY, Optional.empty(), podiums);
        SeasonHistory history = SeasonHistory.of(List.of(record));
        season.recordHistory(history);
        return season;
    }

    private Season seasonWithApproval() {
        Season season = seasonWithTalliesAndPodiums();
        ApprovalChange change = new ApprovalChange(ApprovalReason.SCORERS_WINNER, 10, List.of("Rossi", "9"));
        ManagementProfile profile = ManagementProfile.defaults();
        season.recordManagementApproval(ManagementApproval.opening().applying(List.of(change), profile));
        return season;
    }

    private TallyLedger handMadeLedger() {
        Map<PlayerId, SeasonTally> entries = new LinkedHashMap<>();
        entries.put(idOf(USER_TEAM, Role.FORWARD, 1), new SeasonTally(5, 450, 4, 0, 0));
        entries.put(idOf(USER_TEAM, Role.FORWARD, 2), new SeasonTally(5, 430, 2, 0, 0));
        entries.put(idOf(OTHER_TEAM, Role.FORWARD, 1), new SeasonTally(5, 400, 2, 0, 0));
        entries.put(idOf(USER_TEAM, Role.GOALKEEPER, 1), new SeasonTally(5, 450, 0, 450, 3));
        entries.put(idOf(OTHER_TEAM, Role.GOALKEEPER, 1), new SeasonTally(5, 450, 0, 450, 7));
        entries.put(idOf(FOREIGN_TEAM, Role.FORWARD, 1), new SeasonTally(5, 450, 3, 0, 0));
        entries.put(idOf(FOREIGN_TEAM, Role.GOALKEEPER, 1), new SeasonTally(5, 450, 0, 450, 5));
        entries.put(idOf(OTHER_TEAM, Role.DEFENDER, 1), new SeasonTally(1, 30, 0, 0, 1));
        return TallyLedger.of(entries);
    }

    private TallyLedger generatedLeagueLedger(League generated) {
        List<String> teams = generated.groups().get(0).teamNames();
        String first = teams.get(0);
        String second = teams.get(1);
        Map<PlayerId, SeasonTally> entries = new LinkedHashMap<>();
        entries.put(idOf(generated, first, Role.FORWARD, 1), new SeasonTally(3, 270, 2, 0, 0));
        entries.put(idOf(generated, first, Role.GOALKEEPER, 1), new SeasonTally(3, 270, 0, 270, 4));
        entries.put(idOf(generated, second, Role.DEFENDER, 1), new SeasonTally(1, 30, 0, 0, 1));
        return TallyLedger.of(entries);
    }

    private PlayerId idOf(String team, Role role, int number) {
        return idOf(league, team, role, number);
    }

    private PlayerId idOf(League inLeague, String team, Role role, int number) {
        Player player = RosterSquads.player(inLeague.teamNamed(team).squad(), role, number);
        return inLeague.idOf(team, player.name());
    }

    private PlayerKey keyOf(String team, Role role, int number) {
        return keyOf(league, team, role, number);
    }

    private PlayerKey keyOf(League inLeague, String team, Role role, int number) {
        Player player = RosterSquads.player(inLeague.teamNamed(team).squad(), role, number);
        return new PlayerKey(team, player.name());
    }

    private League league() {
        LeagueGroup upper = RosterSquads.groupOfFour("A", 1, USER_TEAM, OTHER_TEAM, "a3", "a4");
        LeagueGroup lower = RosterSquads.groupOfFour("B", 1, FOREIGN_TEAM, "b2", "b3", "b4");
        return new League(LEAGUE_SEED, List.of(upper, lower), USER_TEAM);
    }

    private Season roundTrip(Season season) {
        byte[] saved = SeasonSaveRoundTripTest.save(season);
        return reader.read(new ByteArrayInputStream(saved));
    }

    private ObjectNode saveOf(Season season) {
        return (ObjectNode) json.readTree(SeasonSaveRoundTripTest.save(season));
    }

    private ObjectNode versionSixSaveOf(Season season) {
        ObjectNode save = saveOf(season);
        save.put("formatVersion", VERSION_WITHOUT_TALLIES);
        save.remove(TALLIES_FIELD);
        record(save).remove(PODIUMS_FIELD);
        return save;
    }

    private InvalidSaveFileException refusedAfter(Consumer<ObjectNode> edit) {
        return refusedAfter(seasonWithTalliesAndPodiums(), edit);
    }

    private InvalidSaveFileException refusedAfter(Season season, Consumer<ObjectNode> edit) {
        ObjectNode save = saveOf(season);
        edit.accept(save);
        byte[] content = json.writeValueAsBytes(save);
        return (InvalidSaveFileException) assertThatThrownBy(() -> reader.read(new ByteArrayInputStream(content)))
                .isInstanceOf(InvalidSaveFileException.class)
                .actual();
    }

    private void repeatTheFirstTally(ObjectNode save) {
        ArrayNode tallies = (ArrayNode) save.get(TALLIES_FIELD);
        tallies.add(tally(save, 0).deepCopy());
    }

    private void addAFourthScorer(ObjectNode save) {
        ArrayNode scorers = (ArrayNode) podium(save, 0).get("scorers");
        ObjectNode fourth = scorer(save, 2).deepCopy();
        PlayerKey fourthPlayer = keyOf(OTHER_TEAM, Role.DEFENDER, 1);
        fourth.put("team", fourthPlayer.teamName());
        fourth.put("player", fourthPlayer.playerName());
        fourth.put("playerId", idOf(OTHER_TEAM, Role.DEFENDER, 1).value());
        fourth.put("position", 4);
        scorers.add(fourth);
    }

    private void repeatTheFirstScorerInTheSecondPlace(ObjectNode save) {
        ObjectNode first = scorer(save, 0);
        scorer(save, 1).put("team", first.get("team").asString());
        scorer(save, 1).put("player", first.get("player").asString());
        scorer(save, 1).put("playerId", first.get("playerId").intValue());
    }

    private ObjectNode tally(ObjectNode save, int index) {
        return (ObjectNode) save.get(TALLIES_FIELD).get(index);
    }

    private ObjectNode record(ObjectNode save) {
        return (ObjectNode) save.get(HISTORY_FIELD).get(0);
    }

    private ObjectNode podium(ObjectNode save, int index) {
        return (ObjectNode) record(save).get(PODIUMS_FIELD).get(index);
    }

    private ObjectNode scorer(ObjectNode save, int row) {
        return (ObjectNode) podium(save, 0).get("scorers").get(row);
    }

    private ObjectNode goalkeeper(ObjectNode save, int row) {
        return (ObjectNode) podium(save, 0).get("goalkeepers").get(row);
    }

    private ObjectNode lastClosingChange(ObjectNode save, int index) {
        return (ObjectNode) save.get("managementApproval").get("lastClosingChanges").get(index);
    }
}
