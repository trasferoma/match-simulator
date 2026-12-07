package org.tasktelemetry.matchsimulator.league.save;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.teamfile.TeamFileReader;
import org.tasktelemetry.matchsimulator.teamfile.TeamFileWriter;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class SeasonWriterTest {

    private final SeasonWriter writer = new SeasonWriter();

    @Test
    void theWholeContentIsHandedToTheStreamInASingleWrite() {
        Season season = new Season(SeasonSaveRoundTripTest.generatedLeagueWithUserTeam());
        RecordingOutput output = new RecordingOutput();

        writer.write(season, output);

        assertThat(output.writes).hasSize(1);
        assertThat(output.writes.get(0)).isEqualTo(SeasonSaveRoundTripTest.save(season));
    }

    @Test
    void aSerializationFailureEmitsNoByteAtAll() {
        Season season = new Season(SeasonSaveRoundTripTest.generatedLeagueWithUserTeam());
        SeasonDocumentMapper failing = new SeasonDocumentMapper(TeamFileWriter.italian(), TeamFileReader.italian(),
                SaveFileErrors.italian()) {
            @Override
            SeasonDocument toDocument(Season ignored) {
                throw new IllegalStateException("serialization failure");
            }
        };
        RecordingOutput output = new RecordingOutput();

        assertThatThrownBy(() -> new SeasonWriter(failing).write(season, output))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("serialization failure");

        assertThat(output.writes).isEmpty();
    }

    @Test
    void aFailureOfTheStreamIsReportedAsAnUncheckedIoError() {
        Season season = new Season(SeasonSaveRoundTripTest.generatedLeagueWithUserTeam());
        OutputStream failing = new OutputStream() {
            @Override
            public void write(int value) throws IOException {
                throw new IOException("disk full");
            }
        };

        assertThatThrownBy(() -> writer.write(season, failing))
                .isInstanceOf(UncheckedIOException.class)
                .hasCauseInstanceOf(IOException.class);
    }

    @Test
    void theUserTeamIsLeftOutOfTheFileWhenThereIsNone() {
        League league = SeasonSaveRoundTripTest.generatedLeagueWithUserTeam();
        League withoutUserTeam = new League(league.seed(), league.groups(), null);
        Season season = new Season(withoutUserTeam);

        JsonNode saved = JsonMapper.builder().build().readTree(SeasonSaveRoundTripTest.save(season));

        assertThat(saved.has("userTeam")).isFalse();
    }

    @Test
    void theSeedAndTheUserTeamAreWritten() {
        League league = SeasonSaveRoundTripTest.generatedLeagueWithUserTeam();
        Season season = new Season(league);

        JsonNode saved = JsonMapper.builder().build().readTree(SeasonSaveRoundTripTest.save(season));

        assertThat(saved.get("seed").longValue()).isEqualTo(league.seed());
        assertThat(saved.get("userTeam").asString()).isEqualTo(league.userTeamName());
    }

    @Test
    void aNullSeasonOrStreamIsRefused() {
        Season season = new Season(SeasonSaveRoundTripTest.generatedLeagueWithUserTeam());

        assertThatNullPointerException().isThrownBy(() -> writer.write(null, new ByteArrayOutputStream()));
        assertThatNullPointerException().isThrownBy(() -> writer.write(season, null));
    }

    private static final class RecordingOutput extends OutputStream {

        private final List<byte[]> writes = new ArrayList<>();

        @Override
        public void write(int value) {
            writes.add(new byte[] {(byte) value});
        }

        @Override
        public void write(byte[] bytes, int offset, int length) {
            byte[] copy = new byte[length];
            System.arraycopy(bytes, offset, copy, 0, length);
            writes.add(copy);
        }
    }
}
