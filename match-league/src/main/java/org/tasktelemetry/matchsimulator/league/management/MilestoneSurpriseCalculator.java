package org.tasktelemetry.matchsimulator.league.management;

import java.util.List;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.transition.MovementProfile;

public final class MilestoneSurpriseCalculator {

    private static final double NO_SURPRISE = 0.0;
    private static final double CERTAIN = 1.0;

    private final ExpectedPositionRanker expectedPositionRanker;
    private final MovementProfile movementProfile;
    private final SurpriseProfile profile;

    public MilestoneSurpriseCalculator(ExpectedPositionRanker expectedPositionRanker,
            MovementProfile movementProfile, SurpriseProfile profile) {
        this.expectedPositionRanker = Objects.requireNonNull(expectedPositionRanker,
                "expected position ranker must not be null");
        this.movementProfile = Objects.requireNonNull(movementProfile, "movement profile must not be null");
        this.profile = Objects.requireNonNull(profile, "surprise profile must not be null");
    }

    public double promotionFactorOf(League league, String userTeam) {
        int expectedPosition = expectedPositionRanker.expectedPositionOf(league, userTeam);
        int groupSize = groupSizeOf(league, userTeam);
        int promotedCount = movementProfile.promotedPerBoundary();
        double surprise = promotionSurpriseOf(expectedPosition, groupSize, promotedCount);
        return factorOf(surprise);
    }

    public double relegationFactorOf(League league, String userTeam) {
        int expectedPosition = expectedPositionRanker.expectedPositionOf(league, userTeam);
        int groupSize = groupSizeOf(league, userTeam);
        int relegatedCount = movementProfile.promotedPerBoundary();
        double surprise = relegationSurpriseOf(expectedPosition, groupSize, relegatedCount);
        return factorOf(surprise);
    }

    public double cupReachFactorOf(double reachProbability) {
        double surprise = CERTAIN - reachProbability;
        return factorOf(surprise);
    }

    private double promotionSurpriseOf(int expectedPosition, int groupSize, int promotedCount) {
        if (expectedPosition <= promotedCount) {
            return NO_SURPRISE;
        }
        int positionsOutsideThePromotionZone = expectedPosition - promotedCount;
        int positionsBelowThePromotionZone = groupSize - promotedCount;
        return (double) positionsOutsideThePromotionZone / positionsBelowThePromotionZone;
    }

    private double relegationSurpriseOf(int expectedPosition, int groupSize, int relegatedCount) {
        int lastSafePosition = groupSize - relegatedCount;
        if (expectedPosition > lastSafePosition) {
            return NO_SURPRISE;
        }
        int positionsOutsideTheRelegationZone = lastSafePosition + 1 - expectedPosition;
        return (double) positionsOutsideTheRelegationZone / lastSafePosition;
    }

    private double factorOf(double surprise) {
        double minFactor = profile.minFactor();
        double factorRatio = profile.maxFactor() / minFactor;
        return minFactor * StrictMath.pow(factorRatio, surprise);
    }

    private int groupSizeOf(League league, String userTeam) {
        List<LeagueGroup> groups = league.groups();
        LeagueGroup userGroup = groups.stream()
                .filter(group -> group.teamNames().contains(userTeam))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("unknown team: " + userTeam));
        return userGroup.teams().size();
    }
}
