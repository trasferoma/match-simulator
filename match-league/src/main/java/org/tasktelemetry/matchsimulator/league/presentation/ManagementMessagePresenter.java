package org.tasktelemetry.matchsimulator.league.presentation;

import java.util.Objects;

import org.tasktelemetry.matchsimulator.league.management.message.ManagementMessage;
import org.tasktelemetry.matchsimulator.league.management.message.ManagementMessageMood;
import org.tasktelemetry.matchsimulator.message.UserMessages;

public final class ManagementMessagePresenter {

    private final UserMessages messages;

    public ManagementMessagePresenter(UserMessages leagueMessages) {
        this.messages = Objects.requireNonNull(leagueMessages, "league messages must not be null");
    }

    public static ManagementMessagePresenter standard(UserMessages leagueMessages) {
        return new ManagementMessagePresenter(leagueMessages);
    }

    public ManagementMessageView viewOf(ManagementMessage message) {
        Objects.requireNonNull(message, "management message must not be null");
        ManagementMessageMood mood = message.mood();
        String title = describeTitle(mood);
        String body = describeBody(message);
        return new ManagementMessageView(mood, title, body);
    }

    private String describeTitle(ManagementMessageMood mood) {
        return messages.text(mood);
    }

    private String describeBody(ManagementMessage message) {
        Object[] arguments = message.arguments().toArray();
        return messages.text(message.reason(), arguments);
    }
}
