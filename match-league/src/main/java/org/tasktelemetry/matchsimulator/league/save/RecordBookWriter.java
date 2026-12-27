package org.tasktelemetry.matchsimulator.league.save;

import java.io.IOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.league.records.RecordBook;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

public final class RecordBookWriter {

    private final RecordBookDocumentMapper documentMapper;
    private final JsonMapper mapper = JsonMapper.builder().build();

    public RecordBookWriter() {
        SaveFileErrors errors = SaveFileErrors.italian();
        this.documentMapper = new RecordBookDocumentMapper(errors);
    }

    public void write(RecordBook book, OutputStream out) {
        Objects.requireNonNull(book, "record book must not be null");
        Objects.requireNonNull(out, "output stream must not be null");
        byte[] content = serialize(book);
        emit(content, out);
    }

    private byte[] serialize(RecordBook book) {
        try {
            RecordBookDocument document = documentMapper.toDocument(book);
            return mapper.writeValueAsBytes(document);
        } catch (JacksonException exception) {
            throw new IllegalStateException("the record book cannot be serialized", exception);
        }
    }

    private void emit(byte[] content, OutputStream out) {
        try {
            out.write(content);
        } catch (IOException exception) {
            throw new UncheckedIOException("the record book cannot be written to the stream", exception);
        }
    }
}
