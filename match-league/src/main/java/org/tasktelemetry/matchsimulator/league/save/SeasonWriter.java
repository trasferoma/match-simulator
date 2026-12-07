package org.tasktelemetry.matchsimulator.league.save;

import java.io.IOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.league.model.Season;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

public final class SeasonWriter {

    private final SeasonDocumentMapper documentMapper;
    private final JsonMapper mapper = JsonMapper.builder().build();

    public SeasonWriter() {
        this.documentMapper = SeasonDocumentMapper.italian();
    }

    SeasonWriter(SeasonDocumentMapper documentMapper) {
        this.documentMapper = documentMapper;
    }

    public void write(Season season, OutputStream out) {
        Objects.requireNonNull(season, "season must not be null");
        Objects.requireNonNull(out, "output stream must not be null");
        byte[] content = serialize(season);
        emit(content, out);
    }

    private byte[] serialize(Season season) {
        try {
            SeasonDocument document = documentMapper.toDocument(season);
            return mapper.writeValueAsBytes(document);
        } catch (JacksonException exception) {
            throw new IllegalStateException("the season cannot be serialized", exception);
        }
    }

    private void emit(byte[] content, OutputStream out) {
        try {
            out.write(content);
        } catch (IOException exception) {
            throw new UncheckedIOException("the season cannot be written to the stream", exception);
        }
    }
}
