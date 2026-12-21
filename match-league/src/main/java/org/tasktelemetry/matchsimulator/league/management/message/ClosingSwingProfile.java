package org.tasktelemetry.matchsimulator.league.management.message;

import java.util.Objects;

import org.tasktelemetry.matchsimulator.league.management.ApprovalBand;

public record ClosingSwingProfile(int minTenths, ApprovalBand firstMediumBand, ApprovalBand firstHighBand) {

    private static final int DEFAULT_MIN_TENTHS = 80;
    private static final ApprovalBand DEFAULT_FIRST_MEDIUM_BAND = ApprovalBand.LUKEWARM;
    private static final ApprovalBand DEFAULT_FIRST_HIGH_BAND = ApprovalBand.SATISFIED;

    public ClosingSwingProfile {
        requireAtLeastOne("closing swing minimum tenths", minTenths);
        Objects.requireNonNull(firstMediumBand, "first medium band must not be null");
        Objects.requireNonNull(firstHighBand, "first high band must not be null");
        requireMediumBandNotTheFirst(firstMediumBand);
        requireHighBandAfterMediumBand(firstMediumBand, firstHighBand);
    }

    public static ClosingSwingProfile defaults() {
        return new ClosingSwingProfile(DEFAULT_MIN_TENTHS, DEFAULT_FIRST_MEDIUM_BAND, DEFAULT_FIRST_HIGH_BAND);
    }

    private static void requireAtLeastOne(String name, int value) {
        if (value < 1) {
            throw new IllegalArgumentException(name + " must be at least 1, found " + value);
        }
    }

    private static void requireMediumBandNotTheFirst(ApprovalBand firstMediumBand) {
        if (firstMediumBand == ApprovalBand.HOSTILE) {
            throw new IllegalArgumentException("first medium band must not be the first band, found "
                    + firstMediumBand);
        }
    }

    private static void requireHighBandAfterMediumBand(ApprovalBand firstMediumBand, ApprovalBand firstHighBand) {
        if (firstHighBand.compareTo(firstMediumBand) <= 0) {
            throw new IllegalArgumentException("first high band must come after the first medium band "
                    + firstMediumBand + ", found " + firstHighBand);
        }
    }
}
