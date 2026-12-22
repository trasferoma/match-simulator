package org.tasktelemetry.matchsimulator.league.management.morale;

import java.util.List;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.league.management.ApprovalScaleProfile;
import org.tasktelemetry.matchsimulator.league.management.ManagementProfile;

public record MoraleProfile(
        int openingTenths,
        int minimumTenths,
        int maximumTenths,
        List<Double> bandFactors) {

    private static final MoraleBand NEUTRAL_BAND = MoraleBand.NORMAL;
    private static final double NEUTRAL_FACTOR = 1.0;
    private static final List<Double> DEFAULT_BAND_FACTORS = List.of(
            0.970, 0.976, 0.982, 0.987, 0.992, 0.995, 0.998, 1.000,
            1.002, 1.005, 1.008, 1.013, 1.018, 1.024, 1.030);

    public MoraleProfile {
        Objects.requireNonNull(bandFactors, "band factors must not be null");
        bandFactors = List.copyOf(bandFactors);
        requireIncreasingScale(minimumTenths, maximumTenths);
        requireOpeningWithinScale(openingTenths, minimumTenths, maximumTenths);
        requireOneFactorPerBand(bandFactors);
        requireStrictlyAscendingPositiveFactors(bandFactors);
        requireNeutralFactorInTheNeutralBand(bandFactors);
    }

    public static MoraleProfile defaults() {
        ManagementProfile management = ManagementProfile.defaults();
        ApprovalScaleProfile scale = management.scale();
        return new MoraleProfile(scale.openingTenths(), scale.minimumTenths(), scale.maximumTenths(),
                DEFAULT_BAND_FACTORS);
    }

    public MoraleBand bandOf(int valueTenths) {
        requireWithinScale(valueTenths);
        int bandCount = MoraleBand.values().length;
        int offsetTenths = valueTenths - minimumTenths;
        int scaleTenths = maximumTenths - minimumTenths;
        int bandIndex = Math.min(bandCount - 1, offsetTenths * bandCount / scaleTenths);
        return MoraleBand.values()[bandIndex];
    }

    public double factorOf(MoraleBand band) {
        return bandFactors.get(band.ordinal());
    }

    public double factorOf(int valueTenths) {
        MoraleBand band = bandOf(valueTenths);
        return factorOf(band);
    }

    private void requireWithinScale(int valueTenths) {
        if (valueTenths < minimumTenths || valueTenths > maximumTenths) {
            throw new IllegalArgumentException("morale value must be within " + minimumTenths + " and "
                    + maximumTenths + ", found " + valueTenths);
        }
    }

    private static void requireIncreasingScale(int minimumTenths, int maximumTenths) {
        if (minimumTenths < 0 || maximumTenths <= minimumTenths) {
            throw new IllegalArgumentException("morale scale must have a non-negative minimum below the maximum,"
                    + " found " + minimumTenths + " and " + maximumTenths);
        }
    }

    private static void requireOpeningWithinScale(int openingTenths, int minimumTenths, int maximumTenths) {
        if (openingTenths < minimumTenths || openingTenths > maximumTenths) {
            throw new IllegalArgumentException("opening morale must be within the scale, found " + openingTenths);
        }
    }

    private static void requireOneFactorPerBand(List<Double> factors) {
        int expected = MoraleBand.values().length;
        if (factors.size() != expected) {
            throw new IllegalArgumentException("band factors must be " + expected + ", one per band, found "
                    + factors.size());
        }
    }

    private static void requireStrictlyAscendingPositiveFactors(List<Double> factors) {
        boolean firstIsPositive = factors.get(0) > 0;
        if (!firstIsPositive) {
            throw new IllegalArgumentException("band factors must be positive, found " + factors);
        }
        for (int index = 1; index < factors.size(); index++) {
            boolean ascends = factors.get(index) > factors.get(index - 1);
            if (!ascends) {
                throw new IllegalArgumentException("band factors must be strictly ascending, found " + factors);
            }
        }
    }

    private static void requireNeutralFactorInTheNeutralBand(List<Double> factors) {
        double neutralBandFactor = factors.get(NEUTRAL_BAND.ordinal());
        if (neutralBandFactor != NEUTRAL_FACTOR) {
            throw new IllegalArgumentException("the factor of band " + NEUTRAL_BAND + " must be " + NEUTRAL_FACTOR
                    + ", found " + neutralBandFactor);
        }
    }
}
