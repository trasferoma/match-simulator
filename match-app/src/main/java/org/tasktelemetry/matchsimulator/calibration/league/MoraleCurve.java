package org.tasktelemetry.matchsimulator.calibration.league;

import java.util.List;
import java.util.stream.IntStream;

import org.tasktelemetry.matchsimulator.league.management.morale.MoraleBand;
import org.tasktelemetry.matchsimulator.league.management.morale.MoraleProfile;

public record MoraleCurve(double maximumEffect, double exponent) {

    private static final double PROVISIONAL_MAXIMUM_EFFECT = 0.03;
    private static final double PROVISIONAL_EXPONENT = 1.5;
    private static final double NEUTRAL_FACTOR = 1.0;

    public MoraleCurve {
        requireEffectBetweenZeroAndOne(maximumEffect);
        requirePositiveExponent(exponent);
    }

    public static MoraleCurve provisional() {
        return new MoraleCurve(PROVISIONAL_MAXIMUM_EFFECT, PROVISIONAL_EXPONENT);
    }

    public List<Double> bandFactors() {
        int bandCount = MoraleBand.values().length;
        return IntStream.range(0, bandCount)
                .mapToObj(this::factorOfBandAt)
                .toList();
    }

    public MoraleProfile moraleProfile() {
        MoraleProfile defaults = MoraleProfile.defaults();
        List<Double> factors = bandFactors();
        return new MoraleProfile(defaults.openingTenths(), defaults.minimumTenths(), defaults.maximumTenths(),
                factors);
    }

    private double factorOfBandAt(int bandIndex) {
        int neutralIndex = MoraleBand.NORMAL.ordinal();
        int lastIndex = MoraleBand.values().length - 1;
        int steps = bandIndex - neutralIndex;
        int stepsToTheEdge = steps < 0 ? neutralIndex : lastIndex - neutralIndex;
        double distance = (double) Math.abs(steps) / stepsToTheEdge;
        double effect = maximumEffect * Math.pow(distance, exponent);
        return steps < 0 ? NEUTRAL_FACTOR - effect : NEUTRAL_FACTOR + effect;
    }

    private static void requireEffectBetweenZeroAndOne(double maximumEffect) {
        if (!(maximumEffect > 0 && maximumEffect < 1)) {
            throw new IllegalArgumentException("maximum effect must be between 0 and 1, found " + maximumEffect);
        }
    }

    private static void requirePositiveExponent(double exponent) {
        if (!(exponent > 0 && Double.isFinite(exponent))) {
            throw new IllegalArgumentException("exponent must be positive and finite, found " + exponent);
        }
    }
}
