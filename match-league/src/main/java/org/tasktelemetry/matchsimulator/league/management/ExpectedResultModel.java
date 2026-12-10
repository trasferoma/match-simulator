package org.tasktelemetry.matchsimulator.league.management;

import java.util.Objects;

public final class ExpectedResultModel {

    private final MatchImpactProfile profile;

    public ExpectedResultModel(MatchImpactProfile profile) {
        this.profile = Objects.requireNonNull(profile, "match impact profile must not be null");
    }

    public static ExpectedResultModel standard() {
        MatchImpactProfile matchImpact = ManagementProfile.defaults().matchImpact();
        return new ExpectedResultModel(matchImpact);
    }

    public double expectedScore(double teamStrength, double opponentStrength, boolean teamPlaysAtHome) {
        requireFiniteAndPositive("team strength", teamStrength);
        requireFiniteAndPositive("opponent strength", opponentStrength);
        double teamFieldFactor = teamPlaysAtHome ? profile.homeFactor() : 1.0;
        double opponentFieldFactor = teamPlaysAtHome ? 1.0 : profile.homeFactor();
        double teamWeight = weightOf(teamStrength, teamFieldFactor);
        double opponentWeight = weightOf(opponentStrength, opponentFieldFactor);
        return teamWeight / (teamWeight + opponentWeight);
    }

    private double weightOf(double strength, double fieldFactor) {
        double raisedStrength = StrictMath.pow(strength, profile.strengthExponent());
        return raisedStrength * fieldFactor;
    }

    private static void requireFiniteAndPositive(String name, double strength) {
        if (!Double.isFinite(strength) || strength <= 0) {
            throw new IllegalArgumentException(name + " must be finite and positive, found " + strength);
        }
    }
}
