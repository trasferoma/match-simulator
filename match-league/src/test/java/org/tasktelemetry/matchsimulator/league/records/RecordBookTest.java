package org.tasktelemetry.matchsimulator.league.records;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class RecordBookTest {

    private static final RecordKey WIN_MARGIN = RecordKey.of(RecordKind.WIN_MARGIN);
    private static final String FIRST_RUN = "first run";
    private static final String SECOND_RUN = "second run";

    @ParameterizedTest
    @CsvSource({
            "WIN_MARGIN, 4, 5, 5, true",
            "WIN_MARGIN, 4, 4, 4, false",
            "WIN_MARGIN, 4, 3, 4, false",
            "FEWEST_SHOTS, 4, 3, 3, true",
            "FEWEST_SHOTS, 4, 4, 4, false",
            "FEWEST_SHOTS, 4, 5, 4, false"
    })
    void onlyAStrictlyBetterValueReplacesTheRecordAndIsAnnounced(RecordKind kind, int written, int offered,
            int expected, boolean announced) {
        RecordKey key = RecordKey.of(kind);
        RecordBook book = bookWith(key, mark(written, "Rovigo", ""));
        RecordCandidate candidate = new RecordCandidate(key, mark(offered, "Adria", ""));

        RecordBookUpdate update = book.with(List.of(candidate));

        assertThat(update.book().markOf(key)).map(RecordMark::value).contains(expected);
        assertThat(update.broken()).hasSize(announced ? 1 : 0);
    }

    @Test
    void theFirstValueIsWrittenWithoutAnAnnouncement() {
        RecordMark first = mark(2, "Rovigo", "");

        RecordBookUpdate update = RecordBook.empty().with(List.of(new RecordCandidate(WIN_MARGIN, first)));

        assertThat(update.book().markOf(WIN_MARGIN)).contains(first);
        assertThat(update.broken()).isEmpty();
    }

    @Test
    void amongCandidatesForTheSameRecordTheBestOneWins() {
        RecordMark written = mark(2, "Rovigo", "");
        RecordMark best = mark(5, "Adria", "");
        List<RecordCandidate> candidates = List.of(
                new RecordCandidate(WIN_MARGIN, mark(3, "Este", "")),
                new RecordCandidate(WIN_MARGIN, best),
                new RecordCandidate(WIN_MARGIN, mark(5, "Lendinara", "")));

        RecordBookUpdate update = bookWith(WIN_MARGIN, written).with(candidates);

        assertThat(update.broken()).containsExactly(new BrokenRecord(WIN_MARGIN, written, best));
    }

    @Test
    void theSameRunImprovingItsOwnRecordIsNotAnnouncedAgain() {
        RecordBook book = bookWith(WIN_MARGIN, mark(5, "Rovigo", FIRST_RUN));
        RecordMark longer = mark(6, "Rovigo", FIRST_RUN);

        RecordBookUpdate update = book.with(List.of(new RecordCandidate(WIN_MARGIN, longer)));

        assertThat(update.book().markOf(WIN_MARGIN)).contains(longer);
        assertThat(update.broken()).isEmpty();
    }

    @Test
    void anotherRunBeatingTheRecordIsAnnounced() {
        RecordMark written = mark(5, "Rovigo", FIRST_RUN);
        RecordMark longer = mark(6, "Rovigo", SECOND_RUN);

        RecordBookUpdate update = bookWith(WIN_MARGIN, written)
                .with(List.of(new RecordCandidate(WIN_MARGIN, longer)));

        assertThat(update.broken()).containsExactly(new BrokenRecord(WIN_MARGIN, written, longer));
    }

    private RecordBook bookWith(RecordKey key, RecordMark mark) {
        return RecordBook.of(Map.of(key, mark));
    }

    private RecordMark mark(int value, String team, String runId) {
        RecordHolder holder = RecordHolder.of(team, 1);
        return new RecordMark(value, holder, runId);
    }
}
