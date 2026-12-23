package org.tasktelemetry.matchsimulator.league.save;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.ByteArrayInputStream;
import java.util.function.Consumer;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;
import org.tasktelemetry.matchsimulator.league.model.Season;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

class SeasonPlayerIdSaveTest {

    private static final int CLOSED_ROUNDS = 2;
    private static final int FORMER_VERSION = 9;
    private static final int UNKNOWN_VERSION = SeasonDocument.FORMAT_VERSION + 1;

    private final JsonMapper json = JsonMapper.builder().build();
    private final SeasonReader reader = new SeasonReader();

    @Test
    void theSavedFileCarriesTheIdsOfEveryTeamAndTheCounter() {
        Season season = baseSeason();
        League league = season.league();

        ObjectNode saved = savedDocumentOf(season);

        assertThat(saved.get("formatVersion").intValue()).isEqualTo(SeasonDocument.FORMAT_VERSION);
        assertThat(saved.get("nextPlayerId").intValue()).isEqualTo(league.nextPlayerId());
        LeagueTeam firstTeam = league.groups().get(0).teams().get(0);
        JsonNode ids = team(saved, 0, 0).get("playerIds");
        assertThat(ids.size()).isEqualTo(firstTeam.playerIds().size());
        assertThat(ids.get(0).intValue()).isEqualTo(firstTeam.playerIds().get(0).value());
    }

    @Test
    void aSeasonIsReadBackWithTheSameIdsAndTheSameCounter() {
        Season season = baseSeason();

        Season resumed = roundTrip(season);

        assertThat(resumed.league()).isEqualTo(season.league());
        assertThat(resumed.league().nextPlayerId()).isEqualTo(season.league().nextPlayerId());
    }

    @Test
    void aFileOfAFormerVersionIsOpenedWithTheIdsInTheOrderOfTheLeagueAndRewrittenInTheCurrentOne() {
        Season season = baseSeason();
        ObjectNode former = savedDocumentOf(season);
        removeTheIds(former);
        former.put("formatVersion", FORMER_VERSION);

        Season opened = read(former);

        assertThat(opened.league()).isEqualTo(season.league());
        ObjectNode rewritten = savedDocumentOf(opened);
        assertThat(rewritten.get("formatVersion").intValue()).isEqualTo(SeasonDocument.FORMAT_VERSION);
        assertThat(rewritten.get("nextPlayerId").intValue()).isEqualTo(season.league().nextPlayerId());
        assertThat(team(rewritten, 0, 0).has("playerIds")).isTrue();
    }

    @Test
    void aFormerFileThatAlreadyCarriesIdFieldsIgnoresThem() {
        Season season = baseSeason();
        ObjectNode former = savedDocumentOf(season);
        former.put("formatVersion", FORMER_VERSION);
        former.put("nextPlayerId", 1);

        Season opened = read(former);

        assertThat(opened.league()).isEqualTo(season.league());
    }

    @Test
    void aFileOfTheCurrentVersionWithoutTheCounterIsRefusedNamingTheField() {
        InvalidSaveFileException exception = refusedAfter(save -> save.remove("nextPlayerId"));

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.MISSING_FIELD);
        assertThat(exception.getMessage()).contains("nextPlayerId");
    }

    @Test
    void aFileOfTheCurrentVersionWithoutTheIdsOfATeamIsRefusedNamingTheTeam() {
        InvalidSaveFileException exception = refusedAfter(save -> team(save, 0, 1).remove("playerIds"));

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.MISSING_FIELD);
        assertThat(exception.getMessage()).contains("groups[0].teams[1].playerIds");
    }

    @Test
    void aListOfIdsOfADifferentLengthThanTheRosterIsRefusedNamingTheTeam() {
        InvalidSaveFileException exception = refusedAfter(save -> {
            ArrayNode ids = (ArrayNode) team(save, 0, 2).get("playerIds");
            ids.remove(0);
        });

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.INCONSISTENT_CONTENT);
        assertThat(exception.getMessage()).contains("groups[0].teams[2]").contains("one player id per player");
    }

    @Test
    void aNonPositiveIdIsRefusedNamingTheItsPosition() {
        InvalidSaveFileException exception = refusedAfter(save -> {
            ArrayNode ids = (ArrayNode) team(save, 0, 0).get("playerIds");
            ids.set(2, json.getNodeFactory().numberNode(0));
        });

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.INCONSISTENT_CONTENT);
        assertThat(exception.getMessage()).contains("groups[0].teams[0].playerIds[2]").contains("positive");
    }

    @Test
    void anIdRepeatedInTheLeagueIsRefused() {
        InvalidSaveFileException exception = refusedAfter(save -> {
            JsonNode firstIds = team(save, 0, 0).get("playerIds");
            team(save, 0, 1).set("playerIds", firstIds.deepCopy());
        });

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.INCONSISTENT_CONTENT);
        assertThat(exception.getMessage()).contains("league").contains("unique in the league");
    }

    @Test
    void aCounterNotBeyondTheHighestIdIsRefused() {
        InvalidSaveFileException exception = refusedAfter(save -> save.put("nextPlayerId", 1));

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.INCONSISTENT_CONTENT);
        assertThat(exception.getMessage()).contains("counter must be beyond");
    }

    @Test
    void theVersionAfterTheCurrentOneIsRefusedAsUnknown() {
        InvalidSaveFileException exception = refusedAfter(save -> save.put("formatVersion", UNKNOWN_VERSION));

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.UNKNOWN_VERSION);
        assertThat(exception.getMessage()).contains("versione " + UNKNOWN_VERSION);
    }

    private InvalidSaveFileException refusedAfter(Consumer<ObjectNode> edit) {
        ObjectNode save = savedDocumentOf(baseSeason());
        edit.accept(save);
        byte[] content = json.writeValueAsBytes(save);
        return (InvalidSaveFileException) assertThatThrownBy(() -> reader.read(new ByteArrayInputStream(content)))
                .isInstanceOf(InvalidSaveFileException.class)
                .actual();
    }

    private void removeTheIds(ObjectNode save) {
        save.remove("nextPlayerId");
        for (JsonNode group : save.get("groups")) {
            for (JsonNode team : group.get("teams")) {
                ((ObjectNode) team).remove("playerIds");
            }
        }
    }

    private Season read(ObjectNode save) {
        byte[] content = json.writeValueAsBytes(save);
        return reader.read(new ByteArrayInputStream(content));
    }

    private Season roundTrip(Season season) {
        ObjectNode saved = savedDocumentOf(season);
        return read(saved);
    }

    private ObjectNode savedDocumentOf(Season season) {
        byte[] saved = SeasonSaveRoundTripTest.save(season);
        return (ObjectNode) json.readTree(saved);
    }

    private ObjectNode team(ObjectNode save, int group, int team) {
        return (ObjectNode) save.get("groups").get(group).get("teams").get(team);
    }

    private Season baseSeason() {
        League league = SeasonSaveRoundTripTest.generatedLeagueWithUserTeam();
        return SeasonSaveRoundTripTest.seasonWithClosedRounds(league, CLOSED_ROUNDS);
    }
}
