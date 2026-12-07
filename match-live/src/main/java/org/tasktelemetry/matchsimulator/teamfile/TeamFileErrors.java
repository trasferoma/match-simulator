package org.tasktelemetry.matchsimulator.teamfile;

import java.nio.file.Path;
import java.util.List;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.coach.squad.SquadRuleViolation;
import org.tasktelemetry.matchsimulator.engine.team.TeamRuleViolation;
import org.tasktelemetry.matchsimulator.message.UserMessages;

final class TeamFileErrors {

    private static final String LIST_SEPARATOR = ", ";

    private final UserMessages messages;

    TeamFileErrors(UserMessages messages) {
        this.messages = messages;
    }

    InvalidTeamFileException inFile(Origin origin, TeamFileProblem problem, Object... arguments) {
        return inFileCausedBy(origin, null, problem, arguments);
    }

    InvalidTeamFileException inFileCausedBy(Origin origin, Throwable cause, TeamFileProblem problem,
            Object... arguments) {
        String reason = messages.text(problem, arguments);
        String message = messages.text(TeamFileErrorFrame.WHOLE_FILE, origin.label(), reason);
        return InvalidTeamFileException.forFile(origin.file(), origin.label(), message, cause);
    }

    InvalidTeamFileException inField(Origin origin, String field, TeamFileProblem problem, Object... arguments) {
        String reason = messages.text(problem, arguments);
        return inField(origin, field, reason);
    }

    InvalidTeamFileException inField(Origin origin, String field, TeamRuleViolation violation) {
        Object[] reasonArguments = readableArguments(violation.arguments());
        String reason = messages.text(violation.rule(), reasonArguments);
        return inField(origin, field, reason);
    }

    InvalidTeamFileException inField(Origin origin, String field, SquadRuleViolation violation) {
        Object[] reasonArguments = readableArguments(violation.arguments());
        String reason = messages.text(violation.rule(), reasonArguments);
        return inField(origin, field, reason);
    }

    private InvalidTeamFileException inField(Origin origin, String field, String reason) {
        String message = messages.text(TeamFileErrorFrame.SINGLE_FIELD, origin.label(), field, reason);
        return InvalidTeamFileException.forField(origin.file(), origin.label(), field, message);
    }

    private Object[] readableArguments(List<Object> arguments) {
        return arguments.stream()
                .map(this::readableArgument)
                .toArray();
    }

    private Object readableArgument(Object argument) {
        if (argument instanceof List<?> items) {
            List<String> texts = items.stream()
                    .map(String::valueOf)
                    .toList();
            return String.join(LIST_SEPARATOR, texts);
        }
        return argument;
    }

    record Origin(Path file, String label) {

        Origin {
            Objects.requireNonNull(label, "team file origin label must not be null");
        }

        static Origin ofFile(Path file) {
            String label = file.toString();
            return new Origin(file, label);
        }

        static Origin ofText(String label) {
            return new Origin(null, label);
        }
    }
}
