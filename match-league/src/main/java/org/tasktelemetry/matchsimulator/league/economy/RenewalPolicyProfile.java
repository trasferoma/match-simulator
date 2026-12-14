package org.tasktelemetry.matchsimulator.league.economy;

public record RenewalPolicyProfile(int startersConsidered, int maximumAge, int replacementSalaryEstimateThousands) {

    public RenewalPolicyProfile {
        ProfileValueUtility.requirePositive("starters considered", startersConsidered);
        ProfileValueUtility.requirePositive("maximum renewal age", maximumAge);
        ProfileValueUtility.requirePositive("replacement salary estimate", replacementSalaryEstimateThousands);
    }
}
