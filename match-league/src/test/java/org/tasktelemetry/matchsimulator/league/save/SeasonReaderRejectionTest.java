package org.tasktelemetry.matchsimulator.league.save;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.function.Consumer;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.Season;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

class SeasonReaderRejectionTest {

    private static final int CLOSED_ROUNDS = 2;

    private final JsonMapper json = JsonMapper.builder().build();
    private final SeasonReader reader = new SeasonReader();

    @Test
    void anUnknownVersionIsRefusedNamingTheVersion() {
        int unknownVersion = SeasonDocument.FORMAT_VERSION + 1;

        InvalidSaveFileException exception = refusedAfter(save -> save.put("formatVersion", unknownVersion));

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.UNKNOWN_VERSION);
        assertThat(exception.getMessage()).contains("versione " + unknownVersion);
    }

    @Test
    void anUnknownVersionIsRefusedEvenWhenTheRestOfTheFileHasAnotherShape() {
        int unknownVersion = SeasonDocument.FORMAT_VERSION + 1;
        String content = "{\"formatVersion\": " + unknownVersion + ",\"squadre\": []}";

        InvalidSaveFileException exception = refusedContent(content);

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.UNKNOWN_VERSION);
    }

    @Test
    void aMissingVersionIsRefusedNamingTheField() {
        InvalidSaveFileException exception = refusedAfter(save -> save.remove("formatVersion"));

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.MISSING_FIELD);
        assertThat(exception.getMessage()).contains("formatVersion");
    }

    @Test
    void aVersionWrittenAsTextIsRefusedAsOfTheWrongType() {
        InvalidSaveFileException exception = refusedAfter(save -> save.put("formatVersion", "1"));

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.WRONG_VALUE_TYPE);
        assertThat(exception.getMessage()).contains("formatVersion");
    }

    @Test
    void aContentThatIsNotJsonIsRefusedNamingTheLine() {
        InvalidSaveFileException exception = refusedContent("{ non json");

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.NOT_JSON);
        assertThat(exception.getMessage()).contains("riga 1");
    }

    @Test
    void twoConcatenatedValidDocumentsAreRefusedAsNotJson() {
        String document = new String(SeasonSaveRoundTripTest.save(baseSeason()), StandardCharsets.UTF_8);

        InvalidSaveFileException exception = refusedContent(document + document);

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.NOT_JSON);
        assertThat(exception.getMessage()).contains("file di salvataggio");
    }

    @Test
    void aValidDocumentFollowedByANumberIsRefusedAsNotJson() {
        String document = new String(SeasonSaveRoundTripTest.save(baseSeason()), StandardCharsets.UTF_8);

        InvalidSaveFileException exception = refusedContent(document + " 5");

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.NOT_JSON);
        assertThat(exception.getMessage()).contains("file di salvataggio");
    }

    @Test
    void anEmptyContentIsRefusedAsNotJson() {
        InvalidSaveFileException exception = refusedContent("");

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.NOT_JSON);
    }

    @Test
    void aJsonThatIsNotAnObjectIsRefusedAsOfTheWrongType() {
        InvalidSaveFileException exception = refusedContent("[1, 2]");

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.WRONG_VALUE_TYPE);
    }

    @Test
    void aContentThatIsNotValidUtf8IsRefusedAsNotReadable() {
        byte[] content = {'{', '"', 'a', (byte) 0xC3, (byte) 0x28, '"', '}'};

        assertThatThrownBy(() -> reader.read(new ByteArrayInputStream(content)))
                .isInstanceOfSatisfying(InvalidSaveFileException.class,
                        exception -> assertThat(exception.problem()).isEqualTo(SaveFileProblem.NOT_READABLE));
    }

    @Test
    void aStreamThatFailsWhileReadingIsRefusedAsNotReadable() {
        InputStream failing = new InputStream() {
            @Override
            public int read() throws IOException {
                throw new IOException("disk failure");
            }
        };

        assertThatThrownBy(() -> reader.read(failing))
                .isInstanceOfSatisfying(InvalidSaveFileException.class,
                        exception -> assertThat(exception.problem()).isEqualTo(SaveFileProblem.NOT_READABLE))
                .hasMessageContaining("non può essere letto");
    }

    @Test
    void aMissingTopLevelFieldIsRefusedNamingIt() {
        for (String field : new String[] {"seed", "groups", "closedRounds"}) {
            InvalidSaveFileException exception = refusedAfter(save -> save.remove(field));

            assertThat(exception.problem()).as(field).isEqualTo(SaveFileProblem.MISSING_FIELD);
            assertThat(exception.getMessage()).as(field).contains("campo " + field);
        }
    }

    @Test
    void aMissingFieldInsideAGroupIsRefusedNamingItsPath() {
        InvalidSaveFileException exception = refusedAfter(save -> group(save, 0).remove("division"));

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.MISSING_FIELD);
        assertThat(exception.getMessage()).contains("groups[0].division");
    }

    @Test
    void aMissingTierIsRefusedNamingTheTeam() {
        InvalidSaveFileException exception = refusedAfter(save -> team(save, 1, 2).remove("tier"));

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.MISSING_FIELD);
        assertThat(exception.getMessage()).contains("groups[1].teams[2].tier");
    }

    @Test
    void aMissingSquadIsRefusedNamingTheTeam() {
        InvalidSaveFileException exception = refusedAfter(save -> team(save, 0, 0).putNull("squad"));

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.MISSING_FIELD);
        assertThat(exception.getMessage()).contains("groups[0].teams[0].squad");
    }

    @Test
    void aMissingResultFieldIsRefusedNamingTheResult() {
        InvalidSaveFileException exception = refusedAfter(save -> result(save, 0, 3).remove("homeGoals"));

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.MISSING_FIELD);
        assertThat(exception.getMessage()).contains("closedRounds[0].results[3].homeGoals");
    }

    @Test
    void aSeedOfTheWrongTypeIsRefusedNamingTheField() {
        InvalidSaveFileException exception = refusedAfter(save -> save.put("seed", "abc"));

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.WRONG_VALUE_TYPE);
        assertThat(exception.getMessage()).contains("seed");
    }

    @Test
    void aTierThatIsNotOneOfTheTiersIsRefusedAsOfTheWrongType() {
        InvalidSaveFileException exception = refusedAfter(save -> team(save, 0, 1).put("tier", "GOLDEN"));

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.WRONG_VALUE_TYPE);
        assertThat(exception.getMessage()).contains("groups[0].teams[1].tier");
    }

    @Test
    void aGoalCountWrittenAsTextIsRefusedAsOfTheWrongType() {
        InvalidSaveFileException exception = refusedAfter(save -> result(save, 1, 0).put("awayGoals", "molti"));

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.WRONG_VALUE_TYPE);
        assertThat(exception.getMessage()).contains("closedRounds[1].results[0].awayGoals");
    }

    @Test
    void aGroupListWrittenAsAnObjectIsRefusedAsOfTheWrongType() {
        InvalidSaveFileException exception = refusedAfter(save -> save.putObject("groups"));

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.WRONG_VALUE_TYPE);
        assertThat(exception.getMessage()).contains("groups");
    }

    @Test
    void anInvalidSquadIsRefusedWithTheReasonOfTheSquadFileAndTheWhereaboutsInTheSave() {
        InvalidSaveFileException exception = refusedAfter(save -> squad(save, 0, 4).remove("coach"));

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.INVALID_SQUAD);
        assertThat(exception.getMessage())
                .contains("groups[0].teams[4].squad")
                .contains("campo coach")
                .contains("il campo manca");
    }

    @Test
    void aSquadCarryingTheTierInsideItIsRefusedAsAnUnknownFieldOfTheSquadFile() {
        InvalidSaveFileException exception = refusedAfter(save -> squad(save, 0, 0).put("tier", "STRONG"));

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.INVALID_SQUAD);
        assertThat(exception.getMessage()).contains("campo tier").contains("il campo non è previsto");
    }

    @Test
    void aCalendarNamingATeamThatIsNotInTheGroupIsRefused() {
        InvalidSaveFileException exception = refusedAfter(save -> fixture(save, 0, 0, 0).put("home", "Squadra Ignota"));

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.INCONSISTENT_CONTENT);
        assertThat(exception.getMessage()).contains("Squadra Ignota");
    }

    @Test
    void aResultThatIsNotInTheCalendarOfItsRoundIsRefused() {
        InvalidSaveFileException exception = refusedAfter(save -> swapHomeAndAway(result(save, 0, 0)));

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.INCONSISTENT_CONTENT);
        assertThat(exception.getMessage()).contains("closedRounds");
    }

    @Test
    void aRoundWithAMissingResultIsRefused() {
        InvalidSaveFileException exception = refusedAfter(save -> results(save, 0).remove(0));

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.INCONSISTENT_CONTENT);
    }

    @Test
    void closedRoundsThatAreNotConsecutiveAreRefusedNamingTheRound() {
        InvalidSaveFileException exception = refusedAfter(save -> closedRound(save, 1).put("round", 3));

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.INCONSISTENT_CONTENT);
        assertThat(exception.getMessage()).contains("closedRounds[1].round").contains("round 3");
    }

    @Test
    void closedRoundsThatDoNotStartFromTheFirstAreRefused() {
        InvalidSaveFileException exception = refusedAfter(save -> closedRound(save, 0).put("round", 2));

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.INCONSISTENT_CONTENT);
        assertThat(exception.getMessage()).contains("closedRounds[0].round");
    }

    @Test
    void aNegativeGoalCountIsRefusedAsInconsistent() {
        InvalidSaveFileException exception = refusedAfter(save -> result(save, 0, 0).put("homeGoals", -1));

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.INCONSISTENT_CONTENT);
        assertThat(exception.getMessage()).contains("closedRounds[0].results[0]");
    }

    @Test
    void aUserTeamThatIsNotInTheLeagueIsRefused() {
        InvalidSaveFileException exception = refusedAfter(save -> save.put("userTeam", "Squadra Inesistente"));

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.INCONSISTENT_CONTENT);
        assertThat(exception.getMessage()).contains("Squadra Inesistente");
    }

    @Test
    void theMessagesAreInItalianAndNameTheSaveFile() {
        InvalidSaveFileException exception = refusedAfter(save -> save.remove("seed"));

        assertThat(exception.getMessage()).contains("file di salvataggio");
    }

    @Test
    void aReaderThatRefusedAFileStillReadsAValidOne() {
        refusedContent("{ non json");
        byte[] valid = SeasonSaveRoundTripTest.save(baseSeason());

        Season season = reader.read(new ByteArrayInputStream(valid));

        assertThat(season.closedRoundCount()).isEqualTo(CLOSED_ROUNDS);
    }

    private InvalidSaveFileException refusedAfter(Consumer<ObjectNode> edit) {
        ObjectNode save = validSave();
        edit.accept(save);
        byte[] content = json.writeValueAsBytes(save);
        return refused(content);
    }

    private InvalidSaveFileException refusedContent(String content) {
        byte[] bytes = content.getBytes(StandardCharsets.UTF_8);
        return refused(bytes);
    }

    private InvalidSaveFileException refused(byte[] content) {
        return (InvalidSaveFileException) assertThatThrownBy(() -> reader.read(new ByteArrayInputStream(content)))
                .isInstanceOf(InvalidSaveFileException.class)
                .actual();
    }

    private Season baseSeason() {
        League league = SeasonSaveRoundTripTest.generatedLeagueWithUserTeam();
        return SeasonSaveRoundTripTest.seasonWithClosedRounds(league, CLOSED_ROUNDS);
    }

    private ObjectNode validSave() {
        byte[] saved = SeasonSaveRoundTripTest.save(baseSeason());
        return (ObjectNode) json.readTree(saved);
    }

    private void swapHomeAndAway(ObjectNode result) {
        String home = result.get("home").asString();
        String away = result.get("away").asString();
        result.put("home", away);
        result.put("away", home);
    }

    private ObjectNode group(ObjectNode save, int group) {
        return (ObjectNode) save.get("groups").get(group);
    }

    private ObjectNode team(ObjectNode save, int group, int team) {
        return (ObjectNode) group(save, group).get("teams").get(team);
    }

    private ObjectNode squad(ObjectNode save, int group, int team) {
        return (ObjectNode) team(save, group, team).get("squad");
    }

    private ObjectNode fixture(ObjectNode save, int group, int round, int fixture) {
        return (ObjectNode) group(save, group).get("calendar").get(round).get(fixture);
    }

    private ObjectNode closedRound(ObjectNode save, int round) {
        return (ObjectNode) save.get("closedRounds").get(round);
    }

    private ArrayNode results(ObjectNode save, int round) {
        JsonNode results = closedRound(save, round).get("results");
        return (ArrayNode) results;
    }

    private ObjectNode result(ObjectNode save, int round, int result) {
        return (ObjectNode) results(save, round).get(result);
    }
}
