package org.tasktelemetry.matchsimulator.league.tally;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.league.rating.PlayerKey;
import org.tasktelemetry.matchsimulator.summary.MatchTallies;
import org.tasktelemetry.matchsimulator.summary.PlayerTally;

class TallyLedgerTest {

    private static final PlayerKey REDS_ROSSI = new PlayerKey("Reds", "Rossi");
    private static final PlayerKey BLUES_ROSSI = new PlayerKey("Blues", "Rossi");

    private static PlayerTally outfield(String team, String player, int minutes, int goals) {
        return new PlayerTally(team, player, minutes, goals, 0, 0);
    }

    @Test
    void emptyHasNoEntries() {
        assertThat(TallyLedger.EMPTY.entries()).isEmpty();
    }

    @Test
    void withMatchAddsOneMatchForEveryPlayerOfBothSides() {
        MatchTallies match = new MatchTallies(
                List.of(outfield("Reds", "Rossi", 90, 2)),
                List.of(new PlayerTally("Blues", "Neri", 90, 0, 90, 2)));

        TallyLedger ledger = TallyLedger.EMPTY.withMatch(match);

        assertThat(ledger.tallyOf(REDS_ROSSI)).contains(new SeasonTally(1, 90, 2, 0, 0));
        assertThat(ledger.tallyOf(new PlayerKey("Blues", "Neri"))).contains(new SeasonTally(1, 90, 0, 90, 2));
    }

    @Test
    void withMatchSumsTheMatchesOfTheSamePlayer() {
        MatchTallies first = new MatchTallies(List.of(outfield("Reds", "Rossi", 90, 1)), List.of());
        MatchTallies second = new MatchTallies(List.of(outfield("Reds", "Rossi", 0, 0)), List.of());

        TallyLedger ledger = TallyLedger.EMPTY.withMatch(first).withMatch(second);

        assertThat(ledger.entries()).hasSize(1);
        assertThat(ledger.tallyOf(REDS_ROSSI)).contains(new SeasonTally(2, 90, 1, 0, 0));
    }

    @Test
    void withMatchLeavesTheOriginalLedgerUntouched() {
        MatchTallies match = new MatchTallies(List.of(outfield("Reds", "Rossi", 90, 1)), List.of());

        TallyLedger updated = TallyLedger.EMPTY.withMatch(match);

        assertThat(TallyLedger.EMPTY.entries()).isEmpty();
        assertThat(updated).isNotEqualTo(TallyLedger.EMPTY);
    }

    @Test
    void playersWithTheSameNameInDifferentTeamsAreKeptApart() {
        MatchTallies match = new MatchTallies(
                List.of(outfield("Reds", "Rossi", 90, 1)),
                List.of(outfield("Blues", "Rossi", 90, 0)));

        TallyLedger ledger = TallyLedger.EMPTY.withMatch(match);

        assertThat(ledger.entries()).hasSize(2);
        assertThat(ledger.tallyOf(REDS_ROSSI).orElseThrow().goals()).isEqualTo(1);
        assertThat(ledger.tallyOf(BLUES_ROSSI).orElseThrow().goals()).isZero();
    }

    @Test
    void entriesAreSortedByTeamThenPlayer() {
        MatchTallies match = new MatchTallies(
                List.of(outfield("Reds", "Rossi", 90, 0), outfield("Reds", "Bianchi", 90, 0)),
                List.of(outfield("Blues", "Verdi", 90, 0)));

        TallyLedger ledger = TallyLedger.EMPTY.withMatch(match);

        assertThat(ledger.entries().keySet()).containsExactly(
                new PlayerKey("Blues", "Verdi"), new PlayerKey("Reds", "Bianchi"), REDS_ROSSI);
    }

    @Test
    void entriesCannotBeModified() {
        TallyLedger ledger = TallyLedger.EMPTY.withMatch(
                new MatchTallies(List.of(outfield("Reds", "Rossi", 90, 1)), List.of()));

        assertThatThrownBy(() -> ledger.entries().clear()).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void ofCopiesTheEntriesSoLaterChangesToTheMapAreNotSeen() {
        Map<PlayerKey, SeasonTally> source = new LinkedHashMap<>();
        source.put(REDS_ROSSI, new SeasonTally(1, 90, 1, 0, 0));
        TallyLedger ledger = TallyLedger.of(source);

        source.put(BLUES_ROSSI, new SeasonTally(1, 90, 0, 0, 0));

        assertThat(ledger.entries()).hasSize(1);
    }

    @Test
    void ofRejectsNullMapKeysAndValues() {
        Map<PlayerKey, SeasonTally> nullValue = new LinkedHashMap<>();
        nullValue.put(REDS_ROSSI, null);
        Map<PlayerKey, SeasonTally> nullKey = new LinkedHashMap<>();
        nullKey.put(null, new SeasonTally(1, 90, 0, 0, 0));

        assertThatThrownBy(() -> TallyLedger.of(null)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> TallyLedger.of(nullValue)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> TallyLedger.of(nullKey)).isInstanceOf(NullPointerException.class);
    }

    @Test
    void ledgersWithTheSameEntriesAreEqual() {
        MatchTallies match = new MatchTallies(List.of(outfield("Reds", "Rossi", 90, 1)), List.of());
        TallyLedger viaMatch = TallyLedger.EMPTY.withMatch(match);
        Map<PlayerKey, SeasonTally> entries = new LinkedHashMap<>();
        entries.put(REDS_ROSSI, new SeasonTally(1, 90, 1, 0, 0));
        TallyLedger viaOf = TallyLedger.of(entries);

        assertThat(viaOf).isEqualTo(viaMatch).hasSameHashCodeAs(viaMatch);
    }

    @Test
    void tallyOfAnUnknownPlayerIsEmpty() {
        assertThat(TallyLedger.EMPTY.tallyOf(REDS_ROSSI)).isEmpty();
    }
}
