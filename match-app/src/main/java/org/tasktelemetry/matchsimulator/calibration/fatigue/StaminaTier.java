package org.tasktelemetry.matchsimulator.calibration.fatigue;

public enum StaminaTier {
    LOW,
    MEDIUM,
    HIGH;

    public static StaminaTier of(int stamina, FatigueMeterConfig config) {
        if (stamina < config.lowStaminaBelow()) {
            return LOW;
        }
        if (stamina < config.highStaminaFrom()) {
            return MEDIUM;
        }
        return HIGH;
    }
}
