package org.tasktelemetry.matchsimulator.engine.config;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.engine.event.FoulSeverity;
import org.tasktelemetry.matchsimulator.engine.team.PlayerAttributes;

public record InjuryConfig(
        double probabilityPerAction,
        DurationRange duration,
        double lightShare,
        double mediumShare,
        int neutralStamina,
        double staminaSlope,
        Map<FoulSeverity, Double> foulInjuryProbability) {

    private static final double DEFAULT_LIGHT_SHARE = 0.60;
    private static final double DEFAULT_MEDIUM_SHARE = 0.30;
    private static final int DEFAULT_NEUTRAL_STAMINA = 70;
    private static final double DEFAULT_STAMINA_SLOPE = 0.03;
    private static final Map<FoulSeverity, Double> DEFAULT_FOUL_INJURY_PROBABILITY = defaultFoulInjuryProbability();

    public InjuryConfig {
        Objects.requireNonNull(duration, "injury duration must not be null");
        requireBelowOne(probabilityPerAction);
        requireProbabilityBelowOne("light share", lightShare);
        requireShare("medium share", mediumShare);
        requireSeriousShareLeft(lightShare, mediumShare);
        requireInScale(neutralStamina);
        requireNotNegativeAndFinite("stamina slope", staminaSlope);
        foulInjuryProbability = probabilityForEverySeverity(foulInjuryProbability);
    }

    public InjuryConfig(double probabilityPerAction, DurationRange duration) {
        this(probabilityPerAction, duration, DEFAULT_LIGHT_SHARE, DEFAULT_MEDIUM_SHARE, DEFAULT_NEUTRAL_STAMINA,
                DEFAULT_STAMINA_SLOPE, DEFAULT_FOUL_INJURY_PROBABILITY);
    }

    public static InjuryConfig defaults() {
        double probabilityPerAction = 0.001;
        DurationRange duration = new DurationRange(60, 150);
        return new InjuryConfig(probabilityPerAction, duration);
    }

    public double seriousShare() {
        return 1.0 - lightShare - mediumShare;
    }

    private static Map<FoulSeverity, Double> defaultFoulInjuryProbability() {
        Map<FoulSeverity, Double> probability = new EnumMap<>(FoulSeverity.class);
        probability.put(FoulSeverity.LIGHT, 0.003);
        probability.put(FoulSeverity.HARD, 0.012);
        probability.put(FoulSeverity.RECKLESS, 0.040);
        return Collections.unmodifiableMap(probability);
    }

    private static Map<FoulSeverity, Double> probabilityForEverySeverity(Map<FoulSeverity, Double> values) {
        Objects.requireNonNull(values, "foul injury probability must not be null");
        Map<FoulSeverity, Double> copy = new EnumMap<>(FoulSeverity.class);
        copy.putAll(values);
        for (FoulSeverity severity : FoulSeverity.values()) {
            Double value = copy.get(severity);
            if (value == null) {
                throw new IllegalArgumentException("foul injury probability needs a value for " + severity);
            }
            requireProbabilityBelowOne("foul injury probability for " + severity, value);
        }
        return Collections.unmodifiableMap(copy);
    }

    private static void requireSeriousShareLeft(double lightShare, double mediumShare) {
        double lightAndMedium = lightShare + mediumShare;
        if (lightAndMedium > 1.0) {
            throw new IllegalArgumentException("light and medium shares must not add up to more than 1.0, but they"
                    + " add up to " + lightAndMedium);
        }
    }

    private static void requireBelowOne(double probability) {
        boolean isBelowOne = probability >= 0.0 && probability < 1.0;
        if (!isBelowOne) {
            throw new IllegalArgumentException("injury probability per action must be at least 0.0 and below 1.0,"
                    + " was " + probability);
        }
    }

    private static void requireProbabilityBelowOne(String name, double probability) {
        boolean isBelowOne = probability >= 0.0 && probability < 1.0;
        if (!isBelowOne) {
            throw new IllegalArgumentException(name + " must be at least 0.0 and below 1.0, was " + probability);
        }
    }

    private static void requireShare(String name, double share) {
        boolean isShare = share >= 0.0 && share <= 1.0;
        if (!isShare) {
            throw new IllegalArgumentException(name + " must be between 0.0 and 1.0, was " + share);
        }
    }

    private static void requireNotNegativeAndFinite(String name, double value) {
        boolean isNotNegativeAndFinite = value >= 0.0 && !Double.isInfinite(value);
        if (!isNotNegativeAndFinite) {
            throw new IllegalArgumentException(name + " must not be negative and must be finite, was " + value);
        }
    }

    private static void requireInScale(int rating) {
        boolean isInScale = rating >= PlayerAttributes.MIN_VALUE && rating <= PlayerAttributes.MAX_VALUE;
        if (!isInScale) {
            throw new IllegalArgumentException("neutral stamina must be between " + PlayerAttributes.MIN_VALUE
                    + " and " + PlayerAttributes.MAX_VALUE + ", was " + rating);
        }
    }
}
