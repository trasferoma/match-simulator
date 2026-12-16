package org.tasktelemetry.matchsimulator.league.economy.negotiation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.LinkedHashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.league.model.PlayerId;

class TalksBookTest {

    private static final PlayerId REDS_ROSSI = PlayerId.of(2);
    private static final PlayerId REDS_VERDI = PlayerId.of(3);
    private static final PlayerId BLUES_NERI = PlayerId.of(1);

    private static TalksBook bookWithThreePlayers() {
        RenewalTalks talks = NegotiationSamples.openTalks();
        Map<PlayerId, RenewalTalks> entries = new LinkedHashMap<>();
        entries.put(REDS_VERDI, talks);
        entries.put(REDS_ROSSI, talks);
        entries.put(BLUES_NERI, talks);
        return TalksBook.of(entries);
    }

    @Test
    void theEntriesAreOrderedByPlayerIdWhateverTheInsertionOrder() {
        TalksBook book = bookWithThreePlayers();

        assertThat(book.entries().keySet()).containsExactly(BLUES_NERI, REDS_ROSSI, REDS_VERDI);
    }

    @Test
    void theEntriesCannotBeChangedFromOutside() {
        TalksBook book = bookWithThreePlayers();
        RenewalTalks talks = NegotiationSamples.openTalks();

        assertThatThrownBy(() -> book.entries().put(REDS_ROSSI, talks))
                .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void changingTheSourceMapAfterwardsDoesNotChangeTheBook() {
        RenewalTalks talks = NegotiationSamples.openTalks();
        Map<PlayerId, RenewalTalks> entries = new LinkedHashMap<>();
        entries.put(REDS_ROSSI, talks);
        TalksBook book = TalksBook.of(entries);

        entries.put(REDS_VERDI, talks);

        assertThat(book.entries()).hasSize(1);
    }

    @Test
    void aNullKeyOrValueIsRefused() {
        Map<PlayerId, RenewalTalks> withNullValue = new LinkedHashMap<>();
        withNullValue.put(REDS_ROSSI, null);
        RenewalTalks talks = NegotiationSamples.openTalks();

        assertThatNullPointerException().isThrownBy(() -> TalksBook.of(withNullValue))
                .withMessageContaining("null value");
        assertThatNullPointerException().isThrownBy(() -> TalksBook.EMPTY.with(null, talks))
                .withMessageContaining("player id must not be null");
        assertThatNullPointerException().isThrownBy(() -> TalksBook.EMPTY.with(REDS_ROSSI, null))
                .withMessageContaining("renewal talks must not be null");
        assertThatNullPointerException().isThrownBy(() -> TalksBook.of(null));
    }

    @Test
    void theTalksOfAMissingPlayerAreEmpty() {
        TalksBook book = bookWithThreePlayers();
        PlayerId missing = PlayerId.of(99);

        assertThat(book.talksOf(missing)).isEmpty();
        assertThat(book.talksOf(REDS_ROSSI)).contains(NegotiationSamples.openTalks());
        assertThat(TalksBook.EMPTY.entries()).isEmpty();
    }

    @Test
    void withAddsOrReplacesWithoutChangingTheOriginalBook() {
        TalksBook original = bookWithThreePlayers();
        RenewalTalks lowered = NegotiationSamples.openTalks().withRemainingGap(500);

        TalksBook updated = original.with(REDS_ROSSI, lowered);

        assertThat(updated.talksOf(REDS_ROSSI)).contains(lowered);
        assertThat(original.talksOf(REDS_ROSSI)).contains(NegotiationSamples.openTalks());
        assertThat(updated.entries()).hasSize(3);
    }

    @Test
    void withoutRemovesOnePlayerWithoutChangingTheOriginalBook() {
        TalksBook original = bookWithThreePlayers();

        TalksBook updated = original.without(REDS_ROSSI);

        assertThat(updated.entries().keySet()).containsExactly(BLUES_NERI, REDS_VERDI);
        assertThat(original.entries()).hasSize(3);
    }

    @Test
    void booksWithTheSameEntriesAreEqual() {
        assertThat(bookWithThreePlayers()).isEqualTo(bookWithThreePlayers());
        assertThat(bookWithThreePlayers()).hasSameHashCodeAs(bookWithThreePlayers());
        assertThat(bookWithThreePlayers()).isNotEqualTo(TalksBook.EMPTY);
    }
}
