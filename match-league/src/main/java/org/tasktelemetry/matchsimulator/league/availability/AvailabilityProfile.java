package org.tasktelemetry.matchsimulator.league.availability;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.engine.event.InjurySeverity;

public record AvailabilityProfile(int suspensionRounds, Map<InjurySeverity, Integer> injuryRounds) {

    private static final int DEFAULT_SUSPENSION_ROUNDS = 2;
    private static final int DEFAULT_LIGHT_INJURY_ROUNDS = 1;
    private static final int DEFAULT_MEDIUM_INJURY_ROUNDS = 4;
    private static final int DEFAULT_SERIOUS_INJURY_ROUNDS = 12;

    public AvailabilityProfile {
        requireAtLeastOne("suspension rounds", suspensionRounds);
        injuryRounds = roundsForEverySeverity(injuryRounds);
    }

    public static AvailabilityProfile defaults() {
        Map<InjurySeverity, Integer> injuryRounds = new EnumMap<>(InjurySeverity.class);
        injuryRounds.put(InjurySeverity.LIGHT, DEFAULT_LIGHT_INJURY_ROUNDS);
        injuryRounds.put(InjurySeverity.MEDIUM, DEFAULT_MEDIUM_INJURY_ROUNDS);
        injuryRounds.put(InjurySeverity.SERIOUS, DEFAULT_SERIOUS_INJURY_ROUNDS);
        return new AvailabilityProfile(DEFAULT_SUSPENSION_ROUNDS, injuryRounds);
    }

    public int roundsOf(InjurySeverity severity) {
        Objects.requireNonNull(severity, "injury severity must not be null");
        return injuryRounds.get(severity);
    }

    private static Map<InjurySeverity, Integer> roundsForEverySeverity(Map<InjurySeverity, Integer> values) {
        Objects.requireNonNull(values, "injury rounds must not be null");
        Map<InjurySeverity, Integer> copy = new EnumMap<>(InjurySeverity.class);
        copy.putAll(values);
        for (InjurySeverity severity : InjurySeverity.values()) {
            Integer rounds = copy.get(severity);
            if (rounds == null) {
                throw new IllegalArgumentException("injury rounds need a value for " + severity);
            }
            requireAtLeastOne("injury rounds for " + severity, rounds);
        }
        return Collections.unmodifiableMap(copy);
    }

    private static void requireAtLeastOne(String name, int rounds) {
        if (rounds < 1) {
            throw new IllegalArgumentException(name + " must be at least 1, was " + rounds);
        }
    }
}
