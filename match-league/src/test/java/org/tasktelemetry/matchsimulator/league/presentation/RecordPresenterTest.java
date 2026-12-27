package org.tasktelemetry.matchsimulator.league.presentation;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.tasktelemetry.matchsimulator.league.records.BrokenRecord;
import org.tasktelemetry.matchsimulator.league.records.CareerTotals;
import org.tasktelemetry.matchsimulator.league.records.MatchReference;
import org.tasktelemetry.matchsimulator.league.records.RecordBook;
import org.tasktelemetry.matchsimulator.league.records.RecordHolder;
import org.tasktelemetry.matchsimulator.league.records.RecordKey;
import org.tasktelemetry.matchsimulator.league.records.RecordKind;
import org.tasktelemetry.matchsimulator.league.records.RecordMark;
import org.tasktelemetry.matchsimulator.league.simulation.MatchCompetition;

class RecordPresenterTest {

    private static final int DIVISIONS = 3;
    private static final String TOTALS_TITLE = "Totali di carriera";
    private static final RecordHolder HOLDER = RecordHolder.of("Rovigo", 2);
    private static final RecordKey TOTAL_WINS = RecordKey.of(RecordKind.TOTAL_WINS);

    private final LeaguePresenter presenter = LeaguePresenter.italian();

    @Test
    void anEmptyBookStillListsEveryRecordGroupedAndBySeries() {
        RecordBoardView view = boardOf(RecordBook.empty(), CareerTotals.none());

        assertThat(view.groups()).extracting(RecordBoardGroupView::title).containsExactly("Partite",
                "Serie di partite", "Stagione in Serie A", "Stagione in Serie B", "Stagione in Serie C",
                "Carriera e società", TOTALS_TITLE);
        List<RecordLineView> lines = linesOf(view);
        long separated = Arrays.stream(RecordKind.values())
                .filter(RecordKind::separatedByDivision)
                .count();
        int expected = RecordKind.values().length + (int) separated * (DIVISIONS - 1);
        assertThat(lines).hasSize(expected);
        assertThat(lines).extracting(RecordLineView::value).containsOnly("non ancora stabilito");
        assertThat(lines).extracting(RecordLineView::holder).containsOnly("");
    }

    @Test
    void theHolderOfATransferRecordNamesTeamSeasonAndPlayer() {
        RecordKey key = RecordKey.of(RecordKind.MOST_EXPENSIVE_PURCHASE);
        RecordHolder holder = RecordHolder.ofTransfer("Rovigo", "Rossi", 2);
        RecordBook book = bookWith(key, 900, holder);

        RecordBoardView view = boardOf(book, CareerTotals.none());

        assertThat(linesOf(view)).extracting(RecordLineView::holder).contains("Rovigo, stagione 2, Rossi");
    }

    @Test
    void theHolderOfAMatchRecordNamesOpponentScoreAndCompetition() {
        MatchReference reference = new MatchReference("Adria", 5, 0, MatchCompetition.CUP, false);
        RecordHolder holder = RecordHolder.ofMatch("Rovigo", 2, reference);
        RecordBook book = bookWith(RecordKey.of(RecordKind.WIN_MARGIN), 5, holder);

        RecordBoardView view = boardOf(book, CareerTotals.none());

        assertThat(linesOf(view)).extracting(RecordLineView::holder)
                .contains("Rovigo, stagione 2, contro Adria: 5-0 (coppa)");
    }

    @Test
    void theCareerTotalsAreAGroupOfTheirOwnAtTheBottomOfBothPages() {
        BrokenRecord total = broken(TOTAL_WINS, 10, 11);
        BrokenRecord match = broken(RecordKey.of(RecordKind.WIN_MARGIN), 4, 5);

        RecordBoardView board = boardOf(RecordBook.empty(), CareerTotals.none());
        RecordNewsView news = presenter.recordNews(List.of(total, match)).orElseThrow();

        assertThat(board.groups().getLast().title()).isEqualTo(TOTALS_TITLE);
        assertThat(news.groups()).extracting(RecordNewsGroupView::title).containsExactly("Partite", TOTALS_TITLE);
    }

    @Test
    void onlyTheTotalLinesCarryTheRunningCareerTotal() {
        CareerTotals totals = CareerTotals.none().plus(Map.of(TOTAL_WINS, 7));

        RecordBoardView view = boardOf(RecordBook.empty(), totals);

        List<RecordLineView> totalLines = view.groups().getLast().lines();
        assertThat(totalLines).extracting(RecordLineView::current).contains("7", "0").doesNotContain("");
        List<RecordLineView> otherLines = view.groups().stream()
                .filter(group -> !group.title().equals(TOTALS_TITLE))
                .flatMap(group -> group.lines().stream())
                .toList();
        assertThat(otherLines).extracting(RecordLineView::current).containsOnly("");
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', quoteCharacter = '"', value = {
            "WIN_MARGIN|5|4|5|4",
            "FASTEST_GOAL_SCORED|10125|10130|2' 5s|2' 10s",
            "HIGHEST_POSSESSION|655|600|65,5%|60,0%",
            "HIGHEST_EXPECTED_GOALS|312|250|3,12|2,50",
            "HIGHEST_MORALE|825|800|82,5|80,0",
            "MOST_EXPENSIVE_SALE|1500|900|1.500K|900K",
            "SEASON_BEST_POSITION|1|3|1°|3°",
            "BEST_CUP_RUN|4|1|4 turni superati|1 turno superato"
    })
    void aBrokenRecordShowsTheNewValueAndThePreviousOneWithItsHolder(RecordKind kind, int current, int previous,
            String currentText, String previousText) {
        String division = kind.separatedByDivision() ? "A" : "";
        BrokenRecord record = broken(new RecordKey(kind, division), previous, current);

        RecordNewsView news = presenter.recordNews(List.of(record)).orElseThrow();

        RecordNewsLineView line = news.groups().getFirst().lines().getFirst();
        assertThat(line.value()).isEqualTo(currentText);
        assertThat(line.holder()).isEqualTo("Rovigo, stagione 2");
        assertThat(line.previous()).isEqualTo("prima " + previousText + ", Rovigo, stagione 2");
    }

    @Test
    void thereIsNoNewsPageWithoutBrokenRecords() {
        assertThat(presenter.recordNews(List.of())).isEmpty();
    }

    @ParameterizedTest
    @CsvSource({
            "READABLE, false, false",
            "UNREADABLE, true, true",
            "NOT_SAVED, true, false"
    })
    void theBookStatusDecidesTheNoticeAndTheResetOffer(RecordBookStatus status, boolean warned,
            boolean resetOffered) {
        RecordBoardView view = presenter.records(RecordBook.empty(), status, CareerTotals.none());

        assertThat(!view.notice().isEmpty()).isEqualTo(warned);
        assertThat(view.reset().isPresent()).isEqualTo(resetOffered);
    }

    private RecordBoardView boardOf(RecordBook book, CareerTotals totals) {
        return presenter.records(book, RecordBookStatus.READABLE, totals);
    }

    private List<RecordLineView> linesOf(RecordBoardView view) {
        return view.groups().stream()
                .flatMap(group -> group.lines().stream())
                .toList();
    }

    private RecordBook bookWith(RecordKey key, int value, RecordHolder holder) {
        RecordMark mark = RecordMark.ofSingleEvent(value, holder);
        return RecordBook.of(Map.of(key, mark));
    }

    private BrokenRecord broken(RecordKey key, int previous, int current) {
        RecordMark previousMark = RecordMark.ofSingleEvent(previous, HOLDER);
        RecordMark currentMark = RecordMark.ofSingleEvent(current, HOLDER);
        return new BrokenRecord(key, previousMark, currentMark);
    }
}
