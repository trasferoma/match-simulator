package org.tasktelemetry.matchsimulator.league.economy.negotiation;

import java.util.Collections;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.SortedMap;
import java.util.TreeMap;

import org.tasktelemetry.matchsimulator.league.rating.PlayerKey;

public final class AttachmentBook {

    public static final AttachmentBook EMPTY = withoutEntries();

    private final SortedMap<PlayerKey, Attachment> attachments;

    private AttachmentBook(SortedMap<PlayerKey, Attachment> attachments) {
        this.attachments = Collections.unmodifiableSortedMap(attachments);
    }

    private static AttachmentBook withoutEntries() {
        SortedMap<PlayerKey, Attachment> noEntries = new TreeMap<>();
        return new AttachmentBook(noEntries);
    }

    public static AttachmentBook of(Map<PlayerKey, Attachment> entries) {
        Objects.requireNonNull(entries, "attachment entries must not be null");
        SortedMap<PlayerKey, Attachment> sorted = new TreeMap<>();
        for (Map.Entry<PlayerKey, Attachment> entry : entries.entrySet()) {
            Objects.requireNonNull(entry.getKey(), "attachment entries must not contain a null key");
            Objects.requireNonNull(entry.getValue(), "attachment entries must not contain a null value");
            sorted.put(entry.getKey(), entry.getValue());
        }
        return new AttachmentBook(sorted);
    }

    public Optional<Attachment> attachmentOf(PlayerKey key) {
        Objects.requireNonNull(key, "player key must not be null");
        Attachment found = attachments.get(key);
        return Optional.ofNullable(found);
    }

    public AttachmentBook with(PlayerKey key, Attachment newAttachment) {
        Objects.requireNonNull(key, "player key must not be null");
        Objects.requireNonNull(newAttachment, "attachment must not be null");
        SortedMap<PlayerKey, Attachment> updated = new TreeMap<>(attachments);
        updated.put(key, newAttachment);
        return new AttachmentBook(updated);
    }

    public SortedMap<PlayerKey, Attachment> entries() {
        return attachments;
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof AttachmentBook book && attachments.equals(book.attachments);
    }

    @Override
    public int hashCode() {
        return attachments.hashCode();
    }

    @Override
    public String toString() {
        return "AttachmentBook" + attachments;
    }
}
