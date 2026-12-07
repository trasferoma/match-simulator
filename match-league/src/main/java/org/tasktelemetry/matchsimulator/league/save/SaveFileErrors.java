package org.tasktelemetry.matchsimulator.league.save;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;

import org.tasktelemetry.matchsimulator.message.UserMessages;
import org.tasktelemetry.matchsimulator.teamfile.InvalidTeamFileException;

final class SaveFileErrors {

    private static final String ITALIAN_RESOURCE = "/league/message/messages_it.properties";

    private final UserMessages messages;

    SaveFileErrors(UserMessages messages) {
        this.messages = messages;
    }

    static SaveFileErrors italian() {
        UserMessages messages = italianMessages();
        return new SaveFileErrors(messages);
    }

    static UserMessages italianMessages() {
        InputStream stream = SaveFileErrors.class.getResourceAsStream(ITALIAN_RESOURCE);
        if (stream == null) {
            throw new IllegalStateException("message file not found in the classpath: " + ITALIAN_RESOURCE);
        }
        try (Reader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
            return UserMessages.read(reader);
        } catch (IOException exception) {
            throw new IllegalStateException("message file cannot be read: " + ITALIAN_RESOURCE, exception);
        }
    }

    InvalidSaveFileException notReadable(Throwable cause) {
        return create(SaveFileProblem.NOT_READABLE, cause);
    }

    InvalidSaveFileException notJson(Throwable cause, int line, int column) {
        return create(SaveFileProblem.NOT_JSON, cause, line, column);
    }

    InvalidSaveFileException missingField(String field) {
        return create(SaveFileProblem.MISSING_FIELD, null, field);
    }

    InvalidSaveFileException wrongValueType(String field, Throwable cause) {
        return create(SaveFileProblem.WRONG_VALUE_TYPE, cause, field);
    }

    InvalidSaveFileException unknownVersion(String version, int supportedVersion) {
        return create(SaveFileProblem.UNKNOWN_VERSION, null, version, supportedVersion);
    }

    InvalidSaveFileException invalidSquad(InvalidTeamFileException cause) {
        return create(SaveFileProblem.INVALID_SQUAD, cause, cause.getMessage());
    }

    InvalidSaveFileException inconsistent(String location, String detail) {
        return create(SaveFileProblem.INCONSISTENT_CONTENT, null, location, detail);
    }

    InvalidSaveFileException inconsistent(String location, RuntimeException cause) {
        return create(SaveFileProblem.INCONSISTENT_CONTENT, cause, location, cause.getMessage());
    }

    private InvalidSaveFileException create(SaveFileProblem problem, Throwable cause, Object... arguments) {
        String message = messages.text(problem, arguments);
        return new InvalidSaveFileException(problem, message, cause);
    }
}
