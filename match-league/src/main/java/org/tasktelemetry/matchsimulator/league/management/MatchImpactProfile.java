package org.tasktelemetry.matchsimulator.league.management;

public record MatchImpactProfile(int leagueWeightTenths, int cupWeightTenths, double strengthExponent,
        double homeFactor) {

    public MatchImpactProfile {
        requirePositiveWeight("league weight", leagueWeightTenths);
        requirePositiveWeight("cup weight", cupWeightTenths);
        requireFiniteAndPositive("strength exponent", strengthExponent);
        requireFiniteAndPositive("home factor", homeFactor);
    }

    private static void requirePositiveWeight(String name, int weightTenths) {
        if (weightTenths <= 0) {
            throw new IllegalArgumentException(name + " must be positive, found " + weightTenths);
        }
    }

    private static void requireFiniteAndPositive(String name, double value) {
        if (!Double.isFinite(value) || value <= 0) {
            throw new IllegalArgumentException(name + " must be finite and positive, found " + value);
        }
    }
}
