package org.tasktelemetry.matchsimulator.league.save;

import org.tasktelemetry.matchsimulator.league.message.LeagueMessages;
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
        return LeagueMessages.italian(ITALIAN_RESOURCE);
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
