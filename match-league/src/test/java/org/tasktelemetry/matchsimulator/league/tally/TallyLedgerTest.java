package org.tasktelemetry.matchsimulator.league.tally;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.LinkedHashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.league.model.PlayerId;
import org.tasktelemetry.matchsimulator.summary.PlayerTally;

class TallyLedgerTest {

    private static final PlayerId BLUES_VERDI = PlayerId.of(1);
    private static final PlayerId REDS_BIANCHI = PlayerId.of(2);
    private static final PlayerId REDS_ROSSI = PlayerId.of(3);
    private static final PlayerId BLUES_ROSSI = PlayerId.of(4);

    private static PlayerTally outfield(int minutes, int goals) {
        return new PlayerTally("team", "player", minutes, goals, 0, 0);
    }

    private static TallyLedger with(TallyLedger ledger, PlayerId id, PlayerTally tally) {
        SeasonTally singleMatch = SeasonTally.ofMatch(tally);
        return ledger.withTally(id, singleMatch);
    }

    @Test
    void emptyHasNoEntries() {
        assertThat(TallyLedger.EMPTY.entries()).isEmpty();
    }

    @Test
    void withTallyAddsOneMatchForEveryPlayer() {
        PlayerTally goalkeeper = new PlayerTally("team", "player", 90, 0, 90, 2);
        TallyLedger withRossi = with(TallyLedger.EMPTY, REDS_ROSSI, outfield(90, 2));

        TallyLedger ledger = with(withRossi, BLUES_VERDI, goalkeeper);

        assertThat(ledger.tallyOf(REDS_ROSSI)).contains(new SeasonTally(1, 90, 2, 0, 0));
        assertThat(ledger.tallyOf(BLUES_VERDI)).contains(new SeasonTally(1, 90, 0, 90, 2));
    }

    @Test
    void withTallySumsTheMatchesOfTheSamePlayer() {
        TallyLedger first = with(TallyLedger.EMPTY, REDS_ROSSI, outfield(90, 1));

        TallyLedger ledger = with(first, REDS_ROSSI, outfield(0, 0));

        assertThat(ledger.entries()).hasSize(1);
        assertThat(ledger.tallyOf(REDS_ROSSI)).contains(new SeasonTally(2, 90, 1, 0, 0));
    }

    @Test
    void withTallyLeavesTheOriginalLedgerUntouched() {
        TallyLedger updated = with(TallyLedger.EMPTY, REDS_ROSSI, outfield(90, 1));

        assertThat(TallyLedger.EMPTY.entries()).isEmpty();
        assertThat(updated).isNotEqualTo(TallyLedger.EMPTY);
    }

    @Test
    void playersWithTheSameNameInDifferentTeamsAreKeptApart() {
        TallyLedger first = with(TallyLedger.EMPTY, REDS_ROSSI, outfield(90, 1));

        TallyLedger ledger = with(first, BLUES_ROSSI, outfield(90, 0));

        assertThat(ledger.entries()).hasSize(2);
        assertThat(ledger.tallyOf(REDS_ROSSI).orElseThrow().goals()).isEqualTo(1);
        assertThat(ledger.tallyOf(BLUES_ROSSI).orElseThrow().goals()).isZero();
    }

    @Test
    void entriesAreSortedByPlayerId() {
        TallyLedger first = with(TallyLedger.EMPTY, REDS_ROSSI, outfield(90, 0));
        TallyLedger second = with(first, REDS_BIANCHI, outfield(90, 0));

        TallyLedger ledger = with(second, BLUES_VERDI, outfield(90, 0));

        assertThat(ledger.entries().keySet()).containsExactly(BLUES_VERDI, REDS_BIANCHI, REDS_ROSSI);
    }

    @Test
    void entriesCannotBeModified() {
        TallyLedger ledger = with(TallyLedger.EMPTY, REDS_ROSSI, outfield(90, 1));

        assertThatThrownBy(() -> ledger.entries().clear()).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void ofCopiesTheEntriesSoLaterChangesToTheMapAreNotSeen() {
        Map<PlayerId, SeasonTally> source = new LinkedHashMap<>();
        source.put(REDS_ROSSI, new SeasonTally(1, 90, 1, 0, 0));
        TallyLedger ledger = TallyLedger.of(source);

        source.put(BLUES_ROSSI, new SeasonTally(1, 90, 0, 0, 0));

        assertThat(ledger.entries()).hasSize(1);
    }

    @Test
    void ofRejectsNullMapKeysAndValues() {
        Map<PlayerId, SeasonTally> nullValue = new LinkedHashMap<>();
        nullValue.put(REDS_ROSSI, null);
        Map<PlayerId, SeasonTally> nullKey = new LinkedHashMap<>();
        nullKey.put(null, new SeasonTally(1, 90, 0, 0, 0));

        assertThatThrownBy(() -> TallyLedger.of(null)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> TallyLedger.of(nullValue)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> TallyLedger.of(nullKey)).isInstanceOf(NullPointerException.class);
    }

    @Test
    void ledgersWithTheSameEntriesAreEqual() {
        TallyLedger viaTally = with(TallyLedger.EMPTY, REDS_ROSSI, outfield(90, 1));
        Map<PlayerId, SeasonTally> entries = new LinkedHashMap<>();
        entries.put(REDS_ROSSI, new SeasonTally(1, 90, 1, 0, 0));
        TallyLedger viaOf = TallyLedger.of(entries);

        assertThat(viaOf).isEqualTo(viaTally).hasSameHashCodeAs(viaTally);
    }

    @Test
    void tallyOfAnUnknownPlayerIsEmpty() {
        assertThat(TallyLedger.EMPTY.tallyOf(REDS_ROSSI)).isEmpty();
    }
}
