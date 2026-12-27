package org.tasktelemetry.matchsimulator.league.save;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.function.Supplier;

import org.tasktelemetry.matchsimulator.league.records.MatchReference;
import org.tasktelemetry.matchsimulator.league.records.RecordBook;
import org.tasktelemetry.matchsimulator.league.records.RecordHolder;
import org.tasktelemetry.matchsimulator.league.records.RecordKey;
import org.tasktelemetry.matchsimulator.league.records.RecordKind;
import org.tasktelemetry.matchsimulator.league.records.RecordMark;
import org.tasktelemetry.matchsimulator.league.records.RecordUnit;
import org.tasktelemetry.matchsimulator.league.save.RecordBookDocument.MatchEntry;
import org.tasktelemetry.matchsimulator.league.save.RecordBookDocument.RecordEntry;
import org.tasktelemetry.matchsimulator.league.simulation.MatchCompetition;

final class RecordBookDocumentMapper {

    private static final String RECORDS_FIELD = "records";

    private final SaveFileErrors errors;

    RecordBookDocumentMapper(SaveFileErrors errors) {
        this.errors = Objects.requireNonNull(errors, "save file errors must not be null");
    }

    RecordBookDocument toDocument(RecordBook book) {
        List<RecordEntry> entries = book.entries().entrySet().stream()
                .map(this::toEntry)
                .toList();
        return new RecordBookDocument(RecordBookDocument.FORMAT_VERSION, entries);
    }

    RecordBook toBook(RecordBookDocument document) {
        List<RecordEntry> entries = requirePresent(document.records(), RECORDS_FIELD);
        SortedMap<RecordKey, RecordMark> marks = new TreeMap<>();
        for (int index = 0; index < entries.size(); index++) {
            String field = RECORDS_FIELD + "[" + index + "]";
            RecordEntry listed = entries.get(index);
            RecordEntry entry = requirePresent(listed, field);
            RecordKey key = toKey(entry, field);
            requireNotRecordedYet(marks, key, field);
            RecordMark mark = toMark(entry, key.kind(), field);
            marks.put(key, mark);
        }
        return RecordBook.of(marks);
    }

    private RecordEntry toEntry(Map.Entry<RecordKey, RecordMark> recorded) {
        RecordKey key = recorded.getKey();
        RecordMark mark = recorded.getValue();
        RecordHolder holder = mark.holder();
        MatchEntry match = holder.match()
                .map(this::toMatchEntry)
                .orElse(null);
        return new RecordEntry(key.kind().name(), key.division(), mark.value(), holder.teamName(),
                holder.playerName(), holder.seasonNumber(), mark.runId(), match);
    }

    private MatchEntry toMatchEntry(MatchReference reference) {
        return new MatchEntry(reference.opponent(), reference.goalsFor(), reference.goalsAgainst(),
                reference.competition().name(), reference.atHome());
    }

    private RecordKey toKey(RecordEntry entry, String field) {
        String kindField = field + ".kind";
        String listedKind = requirePresent(entry.kind(), kindField);
        RecordKind kind = toEnum(RecordKind.class, listedKind, kindField);
        String divisionField = field + ".division";
        String division = requirePresent(entry.division(), divisionField);
        return construct(divisionField, () -> new RecordKey(kind, division));
    }

    private void requireNotRecordedYet(SortedMap<RecordKey, RecordMark> marks, RecordKey key, String field) {
        if (marks.containsKey(key)) {
            throw errors.inconsistent(field, "more than one record for " + key);
        }
    }

    private RecordMark toMark(RecordEntry entry, RecordKind kind, String field) {
        String valueField = field + ".value";
        Integer value = requirePresent(entry.value(), valueField);
        requireReadableValue(kind.unit(), value, valueField);
        RecordHolder holder = toHolder(entry, field);
        String runId = requirePresent(entry.runId(), field + ".runId");
        return new RecordMark(value, holder, runId);
    }

    private void requireReadableValue(RecordUnit unit, int value, String field) {
        if (unit != RecordUnit.MATCH_TIME) {
            return;
        }
        try {
            RecordUnit.instantOf(value);
        } catch (IndexOutOfBoundsException | IllegalArgumentException exception) {
            throw errors.inconsistent(field, exception);
        }
    }

    private RecordHolder toHolder(RecordEntry entry, String field) {
        String teamName = requirePresent(entry.teamName(), field + ".teamName");
        String playerName = requirePresent(entry.playerName(), field + ".playerName");
        Integer seasonNumber = requirePresent(entry.seasonNumber(), field + ".seasonNumber");
        MatchReference matchReference = toMatchReference(entry.match(), field + ".match");
        return construct(field, () -> new RecordHolder(teamName, playerName, seasonNumber, matchReference));
    }

    private MatchReference toMatchReference(MatchEntry match, String field) {
        if (match == null) {
            return null;
        }
        String opponent = requirePresent(match.opponent(), field + ".opponent");
        Integer goalsFor = requirePresent(match.goalsFor(), field + ".goalsFor");
        Integer goalsAgainst = requirePresent(match.goalsAgainst(), field + ".goalsAgainst");
        String competitionField = field + ".competition";
        String listedCompetition = requirePresent(match.competition(), competitionField);
        MatchCompetition competition = toEnum(MatchCompetition.class, listedCompetition, competitionField);
        Boolean atHome = requirePresent(match.atHome(), field + ".atHome");
        return construct(field, () -> new MatchReference(opponent, goalsFor, goalsAgainst, competition, atHome));
    }

    private <E extends Enum<E>> E toEnum(Class<E> type, String text, String field) {
        return construct(field, () -> Enum.valueOf(type, text));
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
