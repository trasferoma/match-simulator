package org.tasktelemetry.matchsimulator.league.seed;

import java.util.Objects;

public final class SeedMixer {

    private static final long GOLDEN_GAMMA = 0x9E3779B97F4A7C15L;
    private static final long FIRST_MULTIPLIER = 0xBF58476D1CE4E5B9L;
    private static final long SECOND_MULTIPLIER = 0x94D049BB133111EBL;

    private SeedMixer() {
    }

    public static long mix(long seed, long value) {
        long state = seed + value * GOLDEN_GAMMA;
        long first = (state ^ (state >>> 30)) * FIRST_MULTIPLIER;
        long second = (first ^ (first >>> 27)) * SECOND_MULTIPLIER;
        return second ^ (second >>> 31);
    }

    public static long ofText(String text) {
        Objects.requireNonNull(text, "text must not be null");
        int textHash = text.hashCode();
        return mix(0L, textHash);
    }
}
