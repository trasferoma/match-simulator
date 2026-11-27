package org.tasktelemetry.matchsimulator.narration;

import java.util.Objects;
import org.tasktelemetry.matchsimulator.message.UserMessages;

public final class SetupDescription {

    private static final String WORD_SEPARATOR = " ";

    private final UserMessages messages;

    public SetupDescription(UserMessages messages) {
        this.messages = Objects.requireNonNull(messages, "messages must not be null");
    }

    public String of(TeamSetup setup) {
        String formation = setup.deployment().label();
        StyleAbbreviation abbreviation = StyleAbbreviation.of(setup.style());
        String style = messages.text(abbreviation);
        return formation + WORD_SEPARATOR + style;
    }
}
