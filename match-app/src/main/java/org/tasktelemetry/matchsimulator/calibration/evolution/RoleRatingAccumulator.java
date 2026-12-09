package org.tasktelemetry.matchsimulator.calibration.evolution;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.engine.team.Role;

final class RoleRatingAccumulator {

    private final Role role;
    private final RatingTargets targets;
    private final int minimumMinutesForCorrelation;
    private final List<Double> levels = new ArrayList<>();
    private final List<Double> seasonAveragesTenths = new ArrayList<>();
    private int votes;
    private long sumTenths;
    private long sumOfSquaresTenths;
    private int minimumTenths = Integer.MAX_VALUE;
    private int maximumTenths = Integer.MIN_VALUE;
    private int votesInRange;
    private int players;
    private int playersWithoutVote;

    RoleRatingAccumulator(Role role, RatingTargets targets, int minimumMinutesForCorrelation) {
        this.role = Objects.requireNonNull(role, "role must not be null");
        this.targets = Objects.requireNonNull(targets, "targets must not be null");
        this.minimumMinutesForCorrelation = minimumMinutesForCorrelation;
    }

    void addVote(int ratingTenths) {
        votes++;
        sumTenths += ratingTenths;
        sumOfSquaresTenths += (long) ratingTenths * ratingTenths;
        minimumTenths = Math.min(minimumTenths, ratingTenths);
        maximumTenths = Math.max(maximumTenths, ratingTenths);
        if (targets.isInRange(ratingTenths)) {
            votesInRange++;
        }
    }

    void addPlayerWithoutVote() {
        players++;
        playersWithoutVote++;
    }

    void addPlayerWithVote(double level, int minutes, int seasonAverageTenths) {
        players++;
        if (minutes >= minimumMinutesForCorrelation) {
            levels.add(level);
            seasonAveragesTenths.add((double) seasonAverageTenths);
        }
    }

    RoleRatingStatistics statistics() {
        double mean = meanTenths();
        double deviation = deviationTenths(mean);
        double shareInRange = shareInRange();
        double correlation = correlation();
        int lowest = votes == 0 ? 0 : minimumTenths;
        int highest = votes == 0 ? 0 : maximumTenths;
        int correlatedPlayers = levels.size();
        return new RoleRatingStatistics(role, votes, mean, deviation, lowest, highest, shareInRange, players,
                playersWithoutVote, correlation, correlatedPlayers);
    }

    private double meanTenths() {
        if (votes == 0) {
            return 0.0;
        }
        return (double) sumTenths / votes;
    }

    private double deviationTenths(double mean) {
        if (votes == 0) {
            return 0.0;
        }
        double meanOfSquares = (double) sumOfSquaresTenths / votes;
        double variance = Math.max(0.0, meanOfSquares - mean * mean);
        return Math.sqrt(variance);
    }

    private double shareInRange() {
        if (votes == 0) {
            return 0.0;
        }
        return (double) votesInRange / votes;
    }

    private double correlation() {
        if (levels.size() < 2) {
            return RoleRatingStatistics.NO_CORRELATION;
        }
        double levelMean = meanOf(levels);
        double averageMean = meanOf(seasonAveragesTenths);
        double covariance = 0.0;
        double levelVariance = 0.0;
        double averageVariance = 0.0;
        for (int index = 0; index < levels.size(); index++) {
            double levelDistance = levels.get(index) - levelMean;
            double averageDistance = seasonAveragesTenths.get(index) - averageMean;
            covariance += levelDistance * averageDistance;
            levelVariance += levelDistance * levelDistance;
            averageVariance += averageDistance * averageDistance;
        }
        if (levelVariance == 0.0 || averageVariance == 0.0) {
            return RoleRatingStatistics.NO_CORRELATION;
        }
        return covariance / Math.sqrt(levelVariance * averageVariance);
    }

    private double meanOf(List<Double> values) {
        return values.stream()
                .mapToDouble(Double::doubleValue)
                .average()
                .orElseThrow();
    }
}
