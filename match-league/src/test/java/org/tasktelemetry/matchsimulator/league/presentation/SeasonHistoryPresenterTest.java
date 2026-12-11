package org.tasktelemetry.matchsimulator.league.presentation;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.league.history.SeasonHistory;
import org.tasktelemetry.matchsimulator.league.history.SeasonRecord;
import org.tasktelemetry.matchsimulator.league.history.UserSeasonOutcome;
import org.tasktelemetry.matchsimulator.league.rating.RatingLedger;
import org.tasktelemetry.matchsimulator.league.transition.CupResultKind;
import org.tasktelemetry.matchsimulator.league.transition.CupSummary;
import org.tasktelemetry.matchsimulator.message.UserMessages;

class SeasonHistoryPresenterTest {

    private final UserMessages messages = LeaguePresenter.italianMessages();
    private final SeasonProgressPresenter progress = SeasonProgressPresenter.standard(messages);
    private final SeasonHistoryPresenter presenter = new SeasonHistoryPresenter(messages, progress);

    @Test
    void oneEntryPerRecordMostRecentFirstWithTheCupLine() {
        SeasonRecord withoutCup = recordWithOutcome(1, "B", 4, new CupSummary(CupResultKind.NOT_IN_CUP, 0, 0));
        SeasonRecord winner = recordWithOutcome(2, "A", 1, new CupSummary(CupResultKind.WINNER, 0, 0));
        SeasonRecord eliminated = recordWithOutcome(3, "A", 3, new CupSummary(CupResultKind.ELIMINATED, 1, 8));
        SeasonHistory history = SeasonHistory.of(List.of(withoutCup, winner, eliminated));

        SeasonHistoryView view = presenter.viewOf(history);

        assertThat(view.title()).isEqualTo("Storico");
        assertThat(view.lines()).containsExactly(
                new SeasonHistoryLineView("Stagione 3: Serie A, 3° posto", "Coppa: eliminata ai quarti di finale"),
                new SeasonHistoryLineView("Stagione 2: Serie A, 1° posto", "Coppa: vincitrice"),
                new SeasonHistoryLineView("Stagione 1: Serie B, 4° posto", ""));
    }

    @Test
    void aRecordWithoutOutcomeIsOnlyTheSeasonNumberWithNoCupLine() {
        SeasonRecord withoutOutcome = new SeasonRecord(2, RatingLedger.EMPTY, Optional.empty());
        SeasonHistory history = SeasonHistory.of(List.of(withoutOutcome));

        SeasonHistoryView view = presenter.viewOf(history);

        assertThat(view.lines()).containsExactly(new SeasonHistoryLineView("Stagione 2", ""));
    }

    @Test
    void anEmptyHistoryShowsTheEmptyTextAndNoLines() {
        SeasonHistoryView view = presenter.viewOf(SeasonHistory.empty());

        assertThat(view.emptyText()).isEqualTo("Nessuna stagione ancora conclusa");
        assertThat(view.lines()).isEmpty();
    }

    @Test
    void theEmptyTextIsAlwaysThereEvenWithRecords() {
        SeasonRecord record = recordWithOutcome(1, "A", 2, new CupSummary(CupResultKind.NOT_IN_CUP, 0, 0));

        SeasonHistoryView view = presenter.viewOf(SeasonHistory.of(List.of(record)));

        assertThat(view.emptyText()).isEqualTo("Nessuna stagione ancora conclusa");
        assertThat(view.lines()).hasSize(1);
    }

    private static SeasonRecord recordWithOutcome(int seasonNumber, String division, int position, CupSummary cup) {
        UserSeasonOutcome outcome = new UserSeasonOutcome(division, position, cup);
        return new SeasonRecord(seasonNumber, RatingLedger.EMPTY, Optional.of(outcome));
    }
}
