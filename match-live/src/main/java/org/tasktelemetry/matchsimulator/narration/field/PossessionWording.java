package org.tasktelemetry.matchsimulator.narration.field;

import java.util.Objects;

import org.tasktelemetry.matchsimulator.dugout.RoleWording;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.message.UserMessages;

public final class PossessionWording {

    private final UserMessages messages;
    private final RoleWording roleWording;

    public PossessionWording(UserMessages messages, RoleWording roleWording) {
        this.messages = Objects.requireNonNull(messages, "messages must not be null");
        this.roleWording = Objects.requireNonNull(roleWording, "role wording must not be null");
    }

    public static PossessionWording italian() {
        UserMessages italian = UserMessages.italian();
        RoleWording roleWording = new RoleWording(italian);
        return new PossessionWording(italian, roleWording);
    }

    public String describe(PitchScene scene) {
        return scene.holder()
                .map(this::describeHolder)
                .orElseGet(this::describeLooseBall);
    }

    private String describeHolder(FieldPlayer holder) {
        Player player = holder.player();
        String role = roleWording.describe(player.role());
        return messages.text(PossessionText.HOLDER, player.name(), role);
    }

    private String describeLooseBall() {
        return messages.text(PossessionText.LOOSE_BALL);
    }
}
