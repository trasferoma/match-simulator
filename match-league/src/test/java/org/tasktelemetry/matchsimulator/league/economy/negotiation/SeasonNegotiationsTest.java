package org.tasktelemetry.matchsimulator.league.economy.negotiation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import java.util.LinkedHashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.league.model.PlayerId;

class SeasonNegotiationsTest {

    private static final PlayerId REDS_ROSSI = PlayerId.of(1);

    private static TalksBook talksBookWithOnePlayer() {
        Map<PlayerId, RenewalTalks> entries = new LinkedHashMap<>();
        entries.put(REDS_ROSSI, NegotiationSamples.openTalks());
        return TalksBook.of(entries);
    }

    private static AttachmentBook attachmentBookWithOnePlayer() {
        Map<PlayerId, Attachment> entries = new LinkedHashMap<>();
        entries.put(REDS_ROSSI, new Attachment(80, 5));
        return AttachmentBook.of(entries);
    }

    @Test
    void noneHasNeitherTalksNorAttachments() {
        SeasonNegotiations none = SeasonNegotiations.none();

        assertThat(none.isEmpty()).isTrue();
        assertThat(none.talks()).isEqualTo(TalksBook.EMPTY);
        assertThat(none.attachments()).isEqualTo(AttachmentBook.EMPTY);
    }

    @Test
    void withTalksReplacesOnlyTheTalks() {
        SeasonNegotiations none = SeasonNegotiations.none();
        TalksBook talks = talksBookWithOnePlayer();

        SeasonNegotiations updated = none.withTalks(talks);

        assertThat(updated.talks()).isEqualTo(talks);
        assertThat(updated.attachments()).isEqualTo(AttachmentBook.EMPTY);
        assertThat(updated.isEmpty()).isFalse();
        assertThat(none.isEmpty()).isTrue();
    }

    @Test
    void withAttachmentsReplacesOnlyTheAttachments() {
        SeasonNegotiations none = SeasonNegotiations.none();
        AttachmentBook attachments = attachmentBookWithOnePlayer();

        SeasonNegotiations updated = none.withAttachments(attachments);

        assertThat(updated.attachments()).isEqualTo(attachments);
        assertThat(updated.talks()).isEqualTo(TalksBook.EMPTY);
        assertThat(updated.isEmpty()).isFalse();
    }

    @Test
    void negotiationsWithOnlyOneOfTheTwoBooksAreNotEmpty() {
        SeasonNegotiations onlyTalks = new SeasonNegotiations(talksBookWithOnePlayer(), AttachmentBook.EMPTY);
        SeasonNegotiations onlyAttachments = new SeasonNegotiations(TalksBook.EMPTY,
                attachmentBookWithOnePlayer());

        assertThat(onlyTalks.isEmpty()).isFalse();
        assertThat(onlyAttachments.isEmpty()).isFalse();
    }

    @Test
    void nullBooksAreRefused() {
        assertThatNullPointerException().isThrownBy(() -> new SeasonNegotiations(null, AttachmentBook.EMPTY))
                .withMessageContaining("talks book");
        assertThatNullPointerException().isThrownBy(() -> new SeasonNegotiations(TalksBook.EMPTY, null))
                .withMessageContaining("attachment book");
    }
}
