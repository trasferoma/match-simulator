package org.tasktelemetry.matchsimulator.league.save;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Named.named;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.Map;
import java.util.function.Consumer;
import java.util.stream.Stream;

import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.tasktelemetry.matchsimulator.engine.event.MatchTime;
import org.tasktelemetry.matchsimulator.engine.state.MatchPeriod;
import org.tasktelemetry.matchsimulator.league.records.MatchReference;
import org.tasktelemetry.matchsimulator.league.records.RecordBook;
import org.tasktelemetry.matchsimulator.league.records.RecordHolder;
import org.tasktelemetry.matchsimulator.league.records.RecordKey;
import org.tasktelemetry.matchsimulator.league.records.RecordKind;
import org.tasktelemetry.matchsimulator.league.records.RecordMark;
import org.tasktelemetry.matchsimulator.league.records.RecordUnit;
import org.tasktelemetry.matchsimulator.league.simulation.MatchCompetition;

import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

class RecordBookReaderTest {

    private static final int MATCH_ENTRY = 0;
    private static final int GOAL_INSTANT_ENTRY = 1;
    private static final int DIVISION_ENTRY = 2;

    private final JsonMapper json = JsonMapper.builder().build();

    static Stream<Named<Consumer<ObjectNode>>> corruptions() {
        return Stream.of(
                named("unknown version", save -> save.put("formatVersion", 2)),
                named("unknown kind", save -> entry(save, MATCH_ENTRY).put("kind", "MOST_OWN_GOALS")),
                named("missing value", save -> entry(save, MATCH_ENTRY).remove("value")),
                named("division on an undivided kind", save -> entry(save, MATCH_ENTRY).put("division", "A")),
                named("divided kind without division", save -> entry(save, DIVISION_ENTRY).put("division", "")),
                named("unreadable goal instant", save -> entry(save, GOAL_INSTANT_ENTRY).put("value", 125)),
                named("same record twice", save -> records(save).add(entry(save, MATCH_ENTRY).deepCopy())));
    }

    @Test
    void aWrittenBookIsReadBackIdentical() {
        RecordBook book = sampleBook();

        RecordBook reread = read(written(book));

        assertThat(reread).isEqualTo(book);
    }

    @ParameterizedTest
    @MethodSource("corruptions")
    void aCorruptedBookIsRefused(Consumer<ObjectNode> corruption) {
        byte[] saved = written(sampleBook());
        ObjectNode save = (ObjectNode) json.readTree(saved);
        corruption.accept(save);
        byte[] corrupted = json.writeValueAsBytes(save);

        assertThatThrownBy(() -> read(corrupted)).isInstanceOf(InvalidSaveFileException.class);
    }

    private static ArrayNode records(ObjectNode save) {
        return (ArrayNode) save.get("records");
    }

    private static ObjectNode entry(ObjectNode save, int index) {
        return (ObjectNode) records(save).get(index);
    }

    private RecordBook sampleBook() {
        MatchReference match = new MatchReference("Adria", 5, 0, MatchCompetition.CUP, true);
        RecordHolder matchHolder = RecordHolder.ofMatch("Rovigo", 2, match);
        RecordHolder teamHolder = RecordHolder.of("Rovigo", 3);
        RecordHolder transferHolder = RecordHolder.ofTransfer("Este", "Mario Rossi", 1);
        MatchTime goalTime = new MatchTime(MatchPeriod.FIRST_HALF, 42);
        int goalInstant = RecordUnit.valueOfInstant(goalTime);
        return RecordBook.of(Map.of(
                RecordKey.of(RecordKind.WIN_MARGIN), RecordMark.ofSingleEvent(5, matchHolder),
                RecordKey.of(RecordKind.FASTEST_GOAL_SCORED), RecordMark.ofSingleEvent(goalInstant, matchHolder),
                new RecordKey(RecordKind.SEASON_MOST_POINTS, "B"), new RecordMark(70, teamHolder, "season 3"),
                RecordKey.of(RecordKind.MOST_EXPENSIVE_PURCHASE), RecordMark.ofSingleEvent(900, transferHolder)));
    }

    private byte[] written(RecordBook book) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        new RecordBookWriter().write(book, out);
        return out.toByteArray();
    }

    private RecordBook read(byte[] content) {
        return new RecordBookReader().read(new ByteArrayInputStream(content));
    }
}
