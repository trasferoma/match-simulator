package org.tasktelemetry.matchsimulator.coach.human;

import java.util.Objects;
import java.util.Optional;

import org.tasktelemetry.matchsimulator.engine.team.Role;

public enum LineupLetter {
    GOALKEEPER(Role.GOALKEEPER),
    DEFENDER(Role.DEFENDER),
    MIDFIELDER(Role.MIDFIELDER),
    FORWARD(Role.FORWARD),
    RESERVE(null);

    private final Role role;

    LineupLetter(Role role) {
        this.role = role;
    }

    public static LineupLetter of(Role role) {
        Objects.requireNonNull(role, "role must not be null");
        return switch (role) {
            case GOALKEEPER -> GOALKEEPER;
            case DEFENDER -> DEFENDER;
            case MIDFIELDER -> MIDFIELDER;
            case FORWARD -> FORWARD;
        };
    }

    public Optional<Role> role() {
        return Optional.ofNullable(role);
    }
}
