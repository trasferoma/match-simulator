package org.tasktelemetry.matchsimulator.league.economy.negotiation;

public record TermDistanceProfile(int pointsPerYearOfDistance, int floorPercentOfValue) {

    private static final int FULL_PERCENT = 100;

    public TermDistanceProfile {
        NegotiationValueUtility.requirePositive("points per year of distance", pointsPerYearOfDistance);
        NegotiationValueUtility.requirePositive("floor percent of value", floorPercentOfValue);
        NegotiationValueUtility.requireAtMost("floor percent of value", floorPercentOfValue, FULL_PERCENT);
    }
}
