package org.tasktelemetry.matchsimulator.calibration.evolution;

import java.util.Objects;

import org.tasktelemetry.matchsimulator.engine.team.Role;

public record RoleRatingStatistics(
        Role role,
        int votes,
        double meanTenths,
        double deviationTenths,
        int minimumTenths,
        int maximumTenths,
        double shareInRange,
        int players,
        int playersWithoutVote,
        double correlation,
        int correlatedPlayers) {

    public static final double NO_CORRELATION = Double.NaN;

    public RoleRatingStatistics {
        Objects.requireNonNull(role, "role must not be null");
        requireNotNegative("votes", votes);
        requireNotNegative("players", players);
        requireNotNegative("players without vote", playersWithoutVote);
        requireShare(shareInRange);
    }

    public double shareWithoutVote() {
        if (players == 0) {
            return 0.0;
        }
        return (double) playersWithoutVote / players;
    }

    public boolean hasCorrelation() {
        return !Double.isNaN(correlation);
    }

    private static void requireNotNegative(String field, int value) {
        if (value < 0) {
            throw new IllegalArgumentException(field + " must not be negative, was " + value);
        }
    }

    private static void requireShare(double share) {
        if (share < 0.0 || share > 1.0) {
            throw new IllegalArgumentException("share in range must be between 0 and 1, was " + share);
        }
    }
}
