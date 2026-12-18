package org.tasktelemetry.matchsimulator.league.presentation;

import java.util.Objects;

import org.tasktelemetry.matchsimulator.league.management.message.ManagementMessageMood;

public record ManagementMessageView(ManagementMessageMood mood, String title, String body) {

    public ManagementMessageView {
        Objects.requireNonNull(mood, "management message mood must not be null");
        requireNotBlank("management message title", title);
        requireNotBlank("management message body", body);
    }

    private static void requireNotBlank(String name, String text) {
        Objects.requireNonNull(text, name + " must not be null");
        if (text.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
    }
}
