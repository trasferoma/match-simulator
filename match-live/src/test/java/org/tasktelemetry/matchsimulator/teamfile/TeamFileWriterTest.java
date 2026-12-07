package org.tasktelemetry.matchsimulator.teamfile;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.engine.team.Player;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class TeamFileWriterTest {

    @TempDir
    Path directory;

    private final TeamFileReader reader = TeamFileReader.italian();
    private final TeamFileWriter writer = TeamFileWriter.italian();

    @Test
    void aSquadWrittenAsTextIsReadBackEqualFromText() {
        Squad squad = reader.read(TeamFileFixture.homeExample());

        String text = writer.toText(squad);

        assertThat(reader.readText(text, "round trip")).isEqualTo(squad);
    }

    @Test
    void aSquadWrittenToAFileIsReadBackEqualFromTheFile() throws IOException {
        Squad squad = reader.read(TeamFileFixture.awayExample());
        Path file = directory.resolve("squad.json");

        Files.writeString(file, writer.toText(squad));

        assertThat(reader.read(file)).isEqualTo(squad);
    }

    @Test
    void theWrittenTextUsesTheItalianRoleTermsAndTheFieldsOfTheFileFormat() {
        Squad squad = reader.read(TeamFileFixture.homeExample());

        JsonNode written = JsonMapper.builder().build().readTree(writer.toText(squad));

        assertThat(written.get("name").asString()).isEqualTo(squad.name());
        assertThat(written.get("coach").get("attributes").get("tacticalReading").intValue())
                .isEqualTo(squad.coach().attributes().tacticalReading());
        assertThat(written.get("players")).hasSize(squad.players().size());
        assertThat(written.get("players").get(0).get("role").asString()).isEqualTo("portiere");
    }

    @Test
    void everyPlayerIsWrittenWithItsAge() {
        Squad squad = squadWithDifferentAges();

        JsonNode written = JsonMapper.builder().build().readTree(writer.toText(squad));

        for (int index = 0; index < squad.players().size(); index++) {
            JsonNode age = written.get("players").get(index).get("age");
            assertThat(age.intValue()).isEqualTo(squad.players().get(index).age());
        }
    }

    @Test
    void aSquadWithDifferentAgesIsReadBackEqualWithTheSameAges() {
        Squad squad = squadWithDifferentAges();

        Squad readBack = reader.readText(writer.toText(squad), "round trip");

        assertThat(readBack).isEqualTo(squad);
        assertThat(readBack.players().stream().map(Player::age).distinct().count()).isGreaterThan(1);
    }

    @Test
    void aSquadReadFromAFileWithoutAgesIsWrittenWithTheDefaultAge() {
        Squad squad = reader.read(TeamFileFixture.homeExample());

        JsonNode written = JsonMapper.builder().build().readTree(writer.toText(squad));

        for (int index = 0; index < squad.players().size(); index++) {
            JsonNode age = written.get("players").get(index).get("age");
            assertThat(age.intValue()).isEqualTo(Player.DEFAULT_AGE);
        }
    }

    @Test
    void aNullSquadIsRefused() {
        assertThatNullPointerException().isThrownBy(() -> writer.toText(null));
    }

    private Squad squadWithDifferentAges() {
        Squad squad = reader.read(TeamFileFixture.homeExample());
        List<Player> players = new ArrayList<>();
        for (int index = 0; index < squad.players().size(); index++) {
            Player player = squad.players().get(index);
            players.add(new Player(player.name(), player.role(), Player.MIN_AGE + index, player.attributes()));
        }
        return new Squad(squad.name(), squad.coach(), players);
    }
}
