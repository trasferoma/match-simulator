package org.tasktelemetry.matchsimulator.league.economy.negotiation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.LinkedHashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.league.model.PlayerId;

class AttachmentBookTest {

    private static final PlayerId REDS_ROSSI = PlayerId.of(2);
    private static final PlayerId REDS_VERDI = PlayerId.of(3);
    private static final PlayerId BLUES_NERI = PlayerId.of(1);

    private static AttachmentBook bookWithThreePlayers() {
        Map<PlayerId, Attachment> entries = new LinkedHashMap<>();
        entries.put(REDS_VERDI, new Attachment(40, -10));
        entries.put(REDS_ROSSI, new Attachment(95, 12));
        entries.put(BLUES_NERI, new Attachment(0, 30));
        return AttachmentBook.of(entries);
    }

    @Test
    void theEntriesAreOrderedByPlayerIdWhateverTheInsertionOrder() {
        AttachmentBook book = bookWithThreePlayers();

        assertThat(book.entries().keySet()).containsExactly(BLUES_NERI, REDS_ROSSI, REDS_VERDI);
    }

    @Test
    void theEntriesCannotBeChangedFromOutside() {
        AttachmentBook book = bookWithThreePlayers();

        assertThatThrownBy(() -> book.entries().put(REDS_ROSSI, new Attachment(50, 0)))
                .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void aNullKeyOrValueIsRefused() {
        Map<PlayerId, Attachment> withNullValue = new LinkedHashMap<>();
        withNullValue.put(REDS_ROSSI, null);
        Attachment attachment = new Attachment(50, 0);

        assertThatNullPointerException().isThrownBy(() -> AttachmentBook.of(withNullValue))
                .withMessageContaining("null value");
        assertThatNullPointerException().isThrownBy(() -> AttachmentBook.EMPTY.with(null, attachment))
                .withMessageContaining("player id must not be null");
        assertThatNullPointerException().isThrownBy(() -> AttachmentBook.EMPTY.with(REDS_ROSSI, null))
                .withMessageContaining("attachment must not be null");
    }

    @Test
    void theAttachmentOfAMissingPlayerIsEmpty() {
        AttachmentBook book = bookWithThreePlayers();
        PlayerId missing = PlayerId.of(99);

        assertThat(book.attachmentOf(missing)).isEmpty();
        assertThat(book.attachmentOf(REDS_ROSSI)).contains(new Attachment(95, 12));
        assertThat(AttachmentBook.EMPTY.entries()).isEmpty();
    }

    @Test
    void withAddsOrReplacesWithoutChangingTheOriginalBook() {
        AttachmentBook original = bookWithThreePlayers();

        AttachmentBook updated = original.with(REDS_ROSSI, new Attachment(10, 0));

        assertThat(updated.attachmentOf(REDS_ROSSI)).contains(new Attachment(10, 0));
        assertThat(original.attachmentOf(REDS_ROSSI)).contains(new Attachment(95, 12));
        assertThat(updated.entries()).hasSize(3);
    }

    @Test
    void thePlayedPercentIsBetweenZeroAndAHundred() {
        assertThat(new Attachment(0, 0).playedPercent()).isZero();
        assertThat(new Attachment(100, 0).playedPercent()).isEqualTo(100);
        assertThatIllegalArgumentException().isThrownBy(() -> new Attachment(-1, 0))
                .withMessageContaining("played percent");
        assertThatIllegalArgumentException().isThrownBy(() -> new Attachment(101, 0))
                .withMessageContaining("played percent");
    }

    @Test
    void theLevelGapMayBeNegativeOrPositive() {
        assertThat(new Attachment(50, -30).levelGapPercent()).isEqualTo(-30);
        assertThat(new Attachment(50, 25).levelGapPercent()).isEqualTo(25);
    }

    @Test
    void booksWithTheSameEntriesAreEqual() {
        assertThat(bookWithThreePlayers()).isEqualTo(bookWithThreePlayers());
        assertThat(bookWithThreePlayers()).hasSameHashCodeAs(bookWithThreePlayers());
    }
}
