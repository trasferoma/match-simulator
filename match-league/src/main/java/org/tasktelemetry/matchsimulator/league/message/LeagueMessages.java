package org.tasktelemetry.matchsimulator.league.message;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.message.UserMessages;

public final class LeagueMessages {

    private LeagueMessages() {
    }

    public static UserMessages italian(String resource) {
        Objects.requireNonNull(resource, "resource must not be null");
        InputStream stream = LeagueMessages.class.getResourceAsStream(resource);
        if (stream == null) {
            throw new IllegalStateException("message file not found in the classpath: " + resource);
        }
        try (Reader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
            return UserMessages.read(reader);
        } catch (IOException exception) {
            throw new IllegalStateException("message file cannot be read: " + resource, exception);
        }
    }
}
