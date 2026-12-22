package org.tasktelemetry.matchsimulator.league.management.morale;

public record TrainingProfile(
        int restMoraleTenths,
        double restStrengthFactor,
        int extraMoraleTenths,
        double extraStrengthFactor,
        int pauseMatches) {

    private static final int DEFAULT_REST_MORALE_TENTHS = 20;
    private static final double DEFAULT_REST_STRENGTH_FACTOR = 0.98;
    private static final int DEFAULT_EXTRA_MORALE_TENTHS = -30;
    private static final double DEFAULT_EXTRA_STRENGTH_FACTOR = 1.02;
    private static final int DEFAULT_PAUSE_MATCHES = 3;

    public TrainingProfile {
        requireFiniteAndPositive("rest strength factor", restStrengthFactor);
        requireFiniteAndPositive("extra strength factor", extraStrengthFactor);
        requireRestDirection(restMoraleTenths, restStrengthFactor);
        requireExtraDirection(extraMoraleTenths, extraStrengthFactor);
        requireNonNegativePause(pauseMatches);
    }

    public static TrainingProfile defaults() {
        return new TrainingProfile(DEFAULT_REST_MORALE_TENTHS, DEFAULT_REST_STRENGTH_FACTOR,
                DEFAULT_EXTRA_MORALE_TENTHS, DEFAULT_EXTRA_STRENGTH_FACTOR, DEFAULT_PAUSE_MATCHES);
    }

    public int moraleShiftTenthsOf(TrainingChoice choice) {
        return switch (choice) {
            case REST -> restMoraleTenths;
            case EXTRA_TRAINING -> extraMoraleTenths;
        };
    }

    public double strengthFactorOf(TrainingChoice choice) {
        return switch (choice) {
            case REST -> restStrengthFactor;
            case EXTRA_TRAINING -> extraStrengthFactor;
        };
    }

    private static void requireFiniteAndPositive(String name, double factor) {
        boolean usable = Double.isFinite(factor) && factor > 0;
        if (!usable) {
            throw new IllegalArgumentException(name + " must be finite and positive, found " + factor);
        }
    }

    private static void requireRestDirection(int moraleTenths, double strengthFactor) {
        if (moraleTenths <= 0 || strengthFactor >= 1) {
            throw new IllegalArgumentException("rest must raise the morale and lower the strength, found "
                    + moraleTenths + " and " + strengthFactor);
        }
    }

    private static void requireExtraDirection(int moraleTenths, double strengthFactor) {
        if (moraleTenths >= 0 || strengthFactor <= 1) {
            throw new IllegalArgumentException("extra training must lower the morale and raise the strength, found "
                    + moraleTenths + " and " + strengthFactor);
        }
    }

    private static void requireNonNegativePause(int pauseMatches) {
        if (pauseMatches < 0) {
            throw new IllegalArgumentException("pause must not be negative, found " + pauseMatches);
        }
    }
}
