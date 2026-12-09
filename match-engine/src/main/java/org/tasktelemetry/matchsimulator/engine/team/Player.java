package org.tasktelemetry.matchsimulator.engine.team;

import java.util.Objects;

public record Player(String name, Role role, int age, PlayerAttributes attributes, DevelopmentTraits traits) {

    public static final int MIN_AGE = 15;
    public static final int MAX_AGE = 45;
    public static final int DEFAULT_AGE = 27;

    public Player {
        Objects.requireNonNull(name, "player name must not be null");
        Objects.requireNonNull(role, "player role must not be null");
        Objects.requireNonNull(attributes, "player attributes must not be null");
        Objects.requireNonNull(traits, "player traits must not be null");
        if (name.isBlank()) {
            throw new TeamRuleViolation(TeamRule.PLAYER_NAME_BLANK, "player name must not be blank");
        }
        requireAgeInRange(age);
    }

    public Player(String name, Role role, int age, PlayerAttributes attributes) {
        this(name, role, age, attributes, DevelopmentTraits.NEUTRAL);
    }

    public Player withTraits(DevelopmentTraits newTraits) {
        return new Player(name, role, age, attributes, newTraits);
    }

    private static void requireAgeInRange(int age) {
        if (age < MIN_AGE || age > MAX_AGE) {
            String message = "player age must be between " + MIN_AGE + " and " + MAX_AGE + ", was " + age;
            throw new TeamRuleViolation(TeamRule.PLAYER_AGE_OUT_OF_RANGE, message, MIN_AGE, MAX_AGE, age);
        }
    }
}
