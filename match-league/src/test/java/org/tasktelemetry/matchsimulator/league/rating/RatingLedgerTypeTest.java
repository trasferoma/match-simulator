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
import org.tasktelemetry.matchsimulator.summary.MatchRatings;
import org.tasktelemetry.matchsimulator.summary.PlayerRating;

class RatingLedgerTypeTest {

    private static final PlayerKey ROSSI_OF_REDS = new PlayerKey("Reds", "Rossi");
    private static final PlayerKey BIANCHI_OF_REDS = new PlayerKey("Reds", "Bianchi");
    private static final PlayerKey ROSSI_OF_BLUES = new PlayerKey("Blues", "Rossi");

    private static PlayerRating rating(String team, String player, int minutes, int tenths) {
        return new PlayerRating(team, player, Role.MIDFIELDER, minutes, tenths);
    }

    private static MatchRatings match(List<PlayerRating> home, List<PlayerRating> away) {
        return new MatchRatings(home, away);
    }

    @Test
    void theEmptyLedgerHasNoEntries() {
        assertThat(RatingLedger.EMPTY.entries()).isEmpty();
        assertThat(RatingLedger.EMPTY.performanceOf(ROSSI_OF_REDS)).isEmpty();
    }

    @Test
    void aMatchAddsOneMatchToEveryPlayerWithARating() {
        MatchRatings first = match(
                List.of(rating("Reds", "Rossi", 90, 60)),
                List.of(rating("Blues", "Rossi", 70, 80)));

        RatingLedger ledger = RatingLedger.EMPTY.withMatch(first);

        assertThat(ledger.performanceOf(ROSSI_OF_REDS)).contains(new SeasonPerformance(1, 90, 5400));
        assertThat(ledger.performanceOf(ROSSI_OF_BLUES)).contains(new SeasonPerformance(1, 70, 5600));
    }

    @Test
    void twoMatchesOfTheSamePlayerAreSummedAndAveragedOnMinutes() {
        MatchRatings first = match(List.of(rating("Reds", "Rossi", 90, 60)), List.of());
        MatchRatings second = match(List.of(rating("Reds", "Rossi", 30, 90)), List.of());

        RatingLedger ledger = RatingLedger.EMPTY.withMatch(first).withMatch(second);

        SeasonPerformance performance = ledger.performanceOf(ROSSI_OF_REDS).orElseThrow();
        assertThat(performance).isEqualTo(new SeasonPerformance(2, 120, 8100));
        assertThat(performance.averageTenths()).isEqualTo(68);
    }

    @Test
    void withMatchLeavesTheOriginalLedgerUnchanged() {
        RatingLedger original = RatingLedger.EMPTY.withMatch(
                match(List.of(rating("Reds", "Rossi", 90, 60)), List.of()));

        RatingLedger updated = original.withMatch(match(List.of(rating("Reds", "Bianchi", 90, 70)), List.of()));

        assertThat(original.entries()).containsOnlyKeys(ROSSI_OF_REDS);
        assertThat(updated.entries()).containsOnlyKeys(BIANCHI_OF_REDS, ROSSI_OF_REDS);
        assertThat(RatingLedger.EMPTY.entries()).isEmpty();
    }

    @Test
    void entriesAreOrderedByTeamThenByNameAndCannotBeModified() {
        MatchRatings match = match(
                List.of(rating("Reds", "Rossi", 90, 60), rating("Reds", "Bianchi", 90, 60)),
                List.of(rating("Blues", "Rossi", 90, 60)));

        RatingLedger ledger = RatingLedger.EMPTY.withMatch(match);

        assertThat(ledger.entries().keySet()).containsExactly(ROSSI_OF_BLUES, BIANCHI_OF_REDS, ROSSI_OF_REDS);
        assertThatThrownBy(() -> ledger.entries().clear()).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void ofCopiesTheGivenEntriesAndSortsThem() {
        Map<PlayerKey, SeasonPerformance> given = new LinkedHashMap<>();
        given.put(ROSSI_OF_REDS, new SeasonPerformance(3, 270, 270 * 62));
        given.put(ROSSI_OF_BLUES, new SeasonPerformance(1, 90, 90 * 55));

        RatingLedger ledger = RatingLedger.of(given);
        given.clear();

        assertThat(ledger.entries().keySet()).containsExactly(ROSSI_OF_BLUES, ROSSI_OF_REDS);
        assertThat(ledger.performanceOf(ROSSI_OF_REDS).orElseThrow().matches()).isEqualTo(3);
    }

    @Test
    void ofRejectsMissingKeysAndValues() {
        Map<PlayerKey, SeasonPerformance> withNullValue = new LinkedHashMap<>();
        withNullValue.put(ROSSI_OF_REDS, null);

        assertThatNullPointerException().isThrownBy(() -> RatingLedger.of(null));
        assertThatNullPointerException().isThrownBy(() -> RatingLedger.of(withNullValue));
    }

    @Test
    void ledgersWithTheSameEntriesAreEqual() {
        MatchRatings match = match(List.of(rating("Reds", "Rossi", 90, 60)), List.of());
        RatingLedger viaMatch = RatingLedger.EMPTY.withMatch(match);
        Map<PlayerKey, SeasonPerformance> entries = new LinkedHashMap<>();
        entries.put(ROSSI_OF_REDS, new SeasonPerformance(1, 90, 5400));

        assertThat(RatingLedger.of(entries)).isEqualTo(viaMatch).hasSameHashCodeAs(viaMatch);
        assertThat(viaMatch).isNotEqualTo(RatingLedger.EMPTY);
    }

    @Test
    void theTeamMeanWeighsOnMinutesOnlyThePlayersAtOrAboveTheMinimum() {
        MatchRatings match = match(
                List.of(rating("Reds", "Rossi", 90, 60), rating("Reds", "Bianchi", 20, 100)),
                List.of(rating("Blues", "Verdi", 90, 40)));
        RatingLedger ledger = RatingLedger.EMPTY.withMatch(match);

        assertThat(ledger.teamMeanTenths("Reds", 45)).isEqualTo(OptionalInt.of(60));
        assertThat(ledger.teamMeanTenths("Reds", 20)).isEqualTo(OptionalInt.of(67));
        assertThat(ledger.teamMeanTenths("Reds", 91)).isEmpty();
        assertThat(ledger.teamMeanTenths("Greens", 0)).isEmpty();
    }

    @Test
    void anAbsentPlayerHasNoPerformance() {
        RatingLedger ledger = RatingLedger.EMPTY.withMatch(
                match(List.of(rating("Reds", "Rossi", 90, 60)), List.of()));

        assertThat(ledger.performanceOf(BIANCHI_OF_REDS)).isEmpty();
    }
}
