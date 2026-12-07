package org.tasktelemetry.matchsimulator.narration;

import java.util.Arrays;
import java.util.Locale;
import java.util.Objects;
import java.util.stream.Collectors;

public final class TeamShortNameConverter {

    private static final String WORD_SEPARATOR = "\\s+";

    public String shortNameOf(String fullName) {
        Objects.requireNonNull(fullName, "fullName must not be null");
        String trimmedName = fullName.strip();
        if (trimmedName.isEmpty()) {
            throw new IllegalArgumentException("fullName must contain at least one non-space character");
        }
        String[] words = trimmedName.split(WORD_SEPARATOR);
        if (words.length == 1) {
            return trimmedName;
        }
        return initialsOf(words);
    }

    private String initialsOf(String[] words) {
        return Arrays.stream(words)
                .map(this::initialOf)
                .collect(Collectors.joining());
    }

    private String initialOf(String word) {
        String firstCharacter = word.substring(0, 1);
        return firstCharacter.toUpperCase(Locale.ROOT);
    }
}
