package org.tasktelemetry.matchsimulator.league.rating;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.league.model.PlayerId;
import org.tasktelemetry.matchsimulator.summary.PlayerRating;

class RatingLedgerTypeTest {

    private static final PlayerId ROSSI_OF_BLUES = PlayerId.of(1);
    private static final PlayerId BIANCHI_OF_REDS = PlayerId.of(2);
    private static final PlayerId ROSSI_OF_REDS = PlayerId.of(3);
    private static final PlayerId VERDI_OF_BLUES = PlayerId.of(4);

    private static RatingLedger with(RatingLedger ledger, PlayerId id, int minutes, int tenths) {
        PlayerRating rating = new PlayerRating("team", "player", Role.MIDFIELDER, minutes, tenths);
        SeasonPerformance singleMatch = SeasonPerformance.ofMatch(rating);
        return ledger.withPerformance(id, singleMatch);
    }

    @Test
    void theEmptyLedgerHasNoEntries() {
        assertThat(RatingLedger.EMPTY.entries()).isEmpty();
        assertThat(RatingLedger.EMPTY.performanceOf(ROSSI_OF_REDS)).isEmpty();
    }

    @Test
    void aMatchAddsOneMatchToEveryPlayerWithARating() {
        RatingLedger withReds = with(RatingLedger.EMPTY, ROSSI_OF_REDS, 90, 60);
        RatingLedger ledger = with(withReds, ROSSI_OF_BLUES, 70, 80);

        assertThat(ledger.performanceOf(ROSSI_OF_REDS)).contains(new SeasonPerformance(1, 90, 5400));
        assertThat(ledger.performanceOf(ROSSI_OF_BLUES)).contains(new SeasonPerformance(1, 70, 5600));
    }

    @Test
    void twoMatchesOfTheSamePlayerAreSummedAndAveragedOnMinutes() {
        RatingLedger first = with(RatingLedger.EMPTY, ROSSI_OF_REDS, 90, 60);
        RatingLedger ledger = with(first, ROSSI_OF_REDS, 30, 90);

        SeasonPerformance performance = ledger.performanceOf(ROSSI_OF_REDS).orElseThrow();
        assertThat(performance).isEqualTo(new SeasonPerformance(2, 120, 8100));
        assertThat(performance.averageTenths()).isEqualTo(68);
    }

    @Test
    void withPerformanceLeavesTheOriginalLedgerUnchanged() {
        RatingLedger original = with(RatingLedger.EMPTY, ROSSI_OF_REDS, 90, 60);

        RatingLedger updated = with(original, BIANCHI_OF_REDS, 90, 70);

        assertThat(original.entries()).containsOnlyKeys(ROSSI_OF_REDS);
        assertThat(updated.entries()).containsOnlyKeys(BIANCHI_OF_REDS, ROSSI_OF_REDS);
        assertThat(RatingLedger.EMPTY.entries()).isEmpty();
    }

    @Test
    void entriesAreOrderedByPlayerIdAndCannotBeModified() {
        RatingLedger first = with(RatingLedger.EMPTY, ROSSI_OF_REDS, 90, 60);
        RatingLedger second = with(first, BIANCHI_OF_REDS, 90, 60);
        RatingLedger ledger = with(second, ROSSI_OF_BLUES, 90, 60);

        assertThat(ledger.entries().keySet()).containsExactly(ROSSI_OF_BLUES, BIANCHI_OF_REDS, ROSSI_OF_REDS);
        assertThatThrownBy(() -> ledger.entries().clear()).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void ofCopiesTheGivenEntriesAndSortsThem() {
        Map<PlayerId, SeasonPerformance> given = new LinkedHashMap<>();
        given.put(ROSSI_OF_REDS, new SeasonPerformance(3, 270, 270 * 62));
        given.put(ROSSI_OF_BLUES, new SeasonPerformance(1, 90, 90 * 55));

        RatingLedger ledger = RatingLedger.of(given);
        given.clear();

        assertThat(ledger.entries().keySet()).containsExactly(ROSSI_OF_BLUES, ROSSI_OF_REDS);
        assertThat(ledger.performanceOf(ROSSI_OF_REDS).orElseThrow().matches()).isEqualTo(3);
    }

    @Test
    void ofRejectsMissingKeysAndValues() {
        Map<PlayerId, SeasonPerformance> withNullValue = new LinkedHashMap<>();
        withNullValue.put(ROSSI_OF_REDS, null);

        assertThatNullPointerException().isThrownBy(() -> RatingLedger.of(null));
        assertThatNullPointerException().isThrownBy(() -> RatingLedger.of(withNullValue));
    }

    @Test
    void ledgersWithTheSameEntriesAreEqual() {
        RatingLedger viaPerformance = with(RatingLedger.EMPTY, ROSSI_OF_REDS, 90, 60);
        Map<PlayerId, SeasonPerformance> entries = new LinkedHashMap<>();
        entries.put(ROSSI_OF_REDS, new SeasonPerformance(1, 90, 5400));

        assertThat(RatingLedger.of(entries)).isEqualTo(viaPerformance).hasSameHashCodeAs(viaPerformance);
        assertThat(viaPerformance).isNotEqualTo(RatingLedger.EMPTY);
    }

    @Test
    void theTeamMeanWeighsOnMinutesOnlyThePlayersAtOrAboveTheMinimum() {
        RatingLedger first = with(RatingLedger.EMPTY, ROSSI_OF_REDS, 90, 60);
        RatingLedger second = with(first, BIANCHI_OF_REDS, 20, 100);
        RatingLedger ledger = with(second, VERDI_OF_BLUES, 90, 40);
        List<PlayerId> reds = List.of(ROSSI_OF_REDS, BIANCHI_OF_REDS);

        assertThat(ledger.teamMeanTenths(reds, 45)).isEqualTo(OptionalInt.of(60));
        assertThat(ledger.teamMeanTenths(reds, 20)).isEqualTo(OptionalInt.of(67));
        assertThat(ledger.teamMeanTenths(reds, 91)).isEmpty();
        assertThat(ledger.teamMeanTenths(List.of(), 0)).isEmpty();
    }

    @Test
    void anAbsentPlayerHasNoPerformance() {
        RatingLedger ledger = with(RatingLedger.EMPTY, ROSSI_OF_REDS, 90, 60);

        assertThat(ledger.performanceOf(BIANCHI_OF_REDS)).isEmpty();
    }
}
