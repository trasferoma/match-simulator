package org.tasktelemetry.matchsimulator.league.economy.negotiation;

import java.util.Objects;

public record SeasonNegotiations(TalksBook talks, AttachmentBook attachments) {

    public SeasonNegotiations {
        Objects.requireNonNull(talks, "talks book must not be null");
        Objects.requireNonNull(attachments, "attachment book must not be null");
    }

    public static SeasonNegotiations none() {
        return new SeasonNegotiations(TalksBook.EMPTY, AttachmentBook.EMPTY);
    }

    public boolean isEmpty() {
        boolean withoutTalks = talks.entries().isEmpty();
        boolean withoutAttachments = attachments.entries().isEmpty();
        return withoutTalks && withoutAttachments;
    }

    public SeasonNegotiations withTalks(TalksBook newTalks) {
        return new SeasonNegotiations(newTalks, attachments);
    }

    public SeasonNegotiations withAttachments(AttachmentBook newAttachments) {
        return new SeasonNegotiations(talks, newAttachments);
    }
}
