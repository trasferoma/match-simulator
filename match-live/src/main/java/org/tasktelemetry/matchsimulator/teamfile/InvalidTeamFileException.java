package org.tasktelemetry.matchsimulator.teamfile;

import java.nio.file.Path;
import java.util.Objects;
import java.util.Optional;

public final class InvalidTeamFileException extends RuntimeException {

    private final transient Path file;
    private final String source;
    private final String field;

    private InvalidTeamFileException(Path file, String source, String field, String message, Throwable cause) {
        super(message, cause);
        this.file = file;
        this.source = source;
        this.field = field;
    }

    static InvalidTeamFileException forFile(Path file, String source, String message, Throwable cause) {
        Objects.requireNonNull(source, "team file source must not be null");
        return new InvalidTeamFileException(file, source, null, message, cause);
    }

    static InvalidTeamFileException forField(Path file, String source, String field, String message) {
        Objects.requireNonNull(source, "team file source must not be null");
        Objects.requireNonNull(field, "field must not be null");
        return new InvalidTeamFileException(file, source, field, message, null);
    }

    /**
     * @return the file the content came from, or null when the content was read from text with only a label.
     */
    public Path file() {
        return file;
    }

    public String source() {
        return source;
    }

    public Optional<String> field() {
        return Optional.ofNullable(field);
    }
}
