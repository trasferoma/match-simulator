package org.tasktelemetry.matchsimulator.dugout;

import java.util.Objects;

import org.tasktelemetry.matchsimulator.coach.human.LineupLetter;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.message.UserMessages;

public final class RoleWording {

    private final UserMessages messages;

    public RoleWording(UserMessages messages) {
        this.messages = Objects.requireNonNull(messages, "messages must not be null");
    }

    public String symbolOf(Role role) {
        LineupLetter letter = LineupLetter.of(role);
        return messages.text(letter);
    }

    public String describe(Role role) {
        DugoutText text = switch (role) {
            case GOALKEEPER -> DugoutText.ROLE_GOALKEEPER;
            case DEFENDER -> DugoutText.ROLE_DEFENDER;
            case MIDFIELDER -> DugoutText.ROLE_MIDFIELDER;
            case FORWARD -> DugoutText.ROLE_FORWARD;
        };
        return messages.text(text);
    }
}
