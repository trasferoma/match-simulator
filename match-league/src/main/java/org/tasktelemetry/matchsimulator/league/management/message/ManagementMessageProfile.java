package org.tasktelemetry.matchsimulator.league.management.message;

import java.util.Objects;

public record ManagementMessageProfile(double cupTieMinSurprise, double leagueMilestoneMinFactor,
        double cupMilestoneMinFactor, int leaderMinGap, int leaderMinRounds, ClosingSwingProfile swing,
        PositionUpsetProfile positionUpset) {

    private static final double DEFAULT_CUP_TIE_MIN_SURPRISE = 0.75;
    private static final double DEFAULT_LEAGUE_MILESTONE_MIN_FACTOR = 0.90;
    private static final double DEFAULT_CUP_MILESTONE_MIN_FACTOR = 1.3;
    private static final int DEFAULT_LEADER_MIN_GAP = 10;
    private static final int DEFAULT_LEADER_MIN_ROUNDS = 5;

    public ManagementMessageProfile {
        requireSurpriseBetweenZeroExcludedAndOne(cupTieMinSurprise);
        requireFiniteAndPositive("league milestone minimum factor", leagueMilestoneMinFactor);
        requireFiniteAndPositive("cup milestone minimum factor", cupMilestoneMinFactor);
        requireCupFactorNotBelowLeagueFactor(leagueMilestoneMinFactor, cupMilestoneMinFactor);
        requireAtLeastOne("leader minimum gap", leaderMinGap);
        requireAtLeastOne("leader minimum rounds", leaderMinRounds);
        Objects.requireNonNull(swing, "closing swing profile must not be null");
        Objects.requireNonNull(positionUpset, "position upset profile must not be null");
    }

    public static ManagementMessageProfile defaults() {
        ClosingSwingProfile swing = ClosingSwingProfile.defaults();
        PositionUpsetProfile positionUpset = PositionUpsetProfile.defaults();
        return new ManagementMessageProfile(DEFAULT_CUP_TIE_MIN_SURPRISE, DEFAULT_LEAGUE_MILESTONE_MIN_FACTOR,
                DEFAULT_CUP_MILESTONE_MIN_FACTOR, DEFAULT_LEADER_MIN_GAP, DEFAULT_LEADER_MIN_ROUNDS, swing,
                positionUpset);
    }

    private static void requireSurpriseBetweenZeroExcludedAndOne(double cupTieMinSurprise) {
        if (!Double.isFinite(cupTieMinSurprise) || cupTieMinSurprise <= 0 || cupTieMinSurprise > 1) {
            throw new IllegalArgumentException("cup tie minimum surprise must be finite and within 0 excluded and 1, "
                    + "found " + cupTieMinSurprise);
        }
    }

    private static void requireFiniteAndPositive(String name, double factor) {
        if (!Double.isFinite(factor) || factor <= 0) {
            throw new IllegalArgumentException(name + " must be finite and positive, found " + factor);
        }
    }

    private static void requireCupFactorNotBelowLeagueFactor(double leagueFactor, double cupFactor) {
        if (cupFactor < leagueFactor) {
            throw new IllegalArgumentException("cup milestone minimum factor must not be below the league one "
                    + leagueFactor + ", found " + cupFactor);
        }
    }

    private static void requireAtLeastOne(String name, int value) {
        if (value < 1) {
            throw new IllegalArgumentException(name + " must be at least 1, found " + value);
        }
    }
}
