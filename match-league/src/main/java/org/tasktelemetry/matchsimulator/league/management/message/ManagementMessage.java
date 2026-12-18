package org.tasktelemetry.matchsimulator.league.management.message;

import java.util.List;
import java.util.Objects;

public record ManagementMessage(ManagementMessageReason reason, List<String> arguments) {

    public ManagementMessage {
        Objects.requireNonNull(reason, "management message reason must not be null");
        Objects.requireNonNull(arguments, "management message arguments must not be null");
        requireNoNullArgument(reason, arguments);
        arguments = List.copyOf(arguments);
        requireArgumentCountOfReason(reason, arguments);
    }

    public ManagementMessageMood mood() {
        return reason.mood();
    }

    private static void requireNoNullArgument(ManagementMessageReason reason, List<String> arguments) {
        if (arguments.stream().anyMatch(Objects::isNull)) {
            throw new NullPointerException("management message " + reason + " arguments must not contain null");
        }
    }

    private static void requireArgumentCountOfReason(ManagementMessageReason reason, List<String> arguments) {
        if (arguments.size() != reason.argumentCount()) {
            throw new IllegalArgumentException("management message " + reason + " must have "
                    + reason.argumentCount() + " arguments, found " + arguments.size());
        }
    }
}
