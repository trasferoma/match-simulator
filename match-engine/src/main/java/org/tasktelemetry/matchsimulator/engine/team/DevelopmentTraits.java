package org.tasktelemetry.matchsimulator.engine.team;

public record DevelopmentTraits(int growth, int resilience) {

    public static final int MIN_VALUE = 1;
    public static final int MAX_VALUE = 100;
    public static final int NEUTRAL_VALUE = (MIN_VALUE + MAX_VALUE) / 2;
    public static final DevelopmentTraits NEUTRAL = new DevelopmentTraits(NEUTRAL_VALUE, NEUTRAL_VALUE);

    public DevelopmentTraits {
        requireInScale("growth", growth);
        requireInScale("resilience", resilience);
    }

    private static void requireInScale(String trait, int value) {
        if (value < MIN_VALUE || value > MAX_VALUE) {
            String message = "trait " + trait + " must be between " + MIN_VALUE + " and " + MAX_VALUE + ", was "
                    + value;
            throw new TeamRuleViolation(TeamRule.TRAIT_OUT_OF_SCALE, message, trait, MIN_VALUE, MAX_VALUE, value);
        }
    }
}
