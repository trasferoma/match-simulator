package org.tasktelemetry.matchsimulator.league.generation;

import java.util.List;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.engine.team.Player;

public record AgeProfile(
        int minimumAge,
        int maximumAge,
        int peakFromAge,
        int peakToAge,
        int youthPenaltyPerYear,
        int veteranPenaltyPerYear) {

    public AgeProfile {
        requireOrdered("generation ages", minimumAge, maximumAge);
        requireOrdered("peak ages", peakFromAge, peakToAge);
        requireWithinPlayerAges(minimumAge, maximumAge);
        requirePeakWithinGenerationAges(minimumAge, maximumAge, peakFromAge, peakToAge);
        requireNotNegative("youth penalty per year", youthPenaltyPerYear);
        requireNotNegative("veteran penalty per year", veteranPenaltyPerYear);
    }

    public static AgeProfile defaults() {
        return new AgeProfile(17, 36, 26, 31, 1, 1);
    }

    public int penaltyOf(int age) {
        if (age < peakFromAge) {
            return (peakFromAge - age) * youthPenaltyPerYear;
        }
        if (age > peakToAge) {
            return (age - peakToAge) * veteranPenaltyPerYear;
        }
        return 0;
    }

    public List<Integer> shiftsOf(List<Integer> ages) {
        Objects.requireNonNull(ages, "ages must not be null");
        if (ages.isEmpty()) {
            throw new IllegalArgumentException("a roster needs at least one age");
        }
        List<Integer> agePenalties = ages.stream()
                .map(this::penaltyOf)
                .toList();
        double meanPenalty = meanOf(agePenalties);
        return agePenalties.stream()
                .map(penalty -> shiftOf(penalty, meanPenalty))
                .toList();
    }

    public int maximumShift() {
        int youngestPenalty = penaltyOf(minimumAge);
        int oldestPenalty = penaltyOf(maximumAge);
        return Math.max(youngestPenalty, oldestPenalty);
    }

    private static int shiftOf(int penalty, double meanPenalty) {
        double distanceFromMean = meanPenalty - penalty;
        return (int) Math.round(distanceFromMean);
    }

    private static double meanOf(List<Integer> values) {
        return values.stream()
                .mapToInt(Integer::intValue)
                .average()
                .orElseThrow();
    }

    private static void requireOrdered(String description, int from, int to) {
        if (from > to) {
            throw new IllegalArgumentException(description + " must not be inverted, was " + from + " to " + to);
        }
    }

    private static void requireWithinPlayerAges(int minimumAge, int maximumAge) {
        boolean isWithin = minimumAge >= Player.MIN_AGE && maximumAge <= Player.MAX_AGE;
        if (!isWithin) {
            throw new IllegalArgumentException("generation ages must lie between " + Player.MIN_AGE + " and "
                    + Player.MAX_AGE + ", was " + minimumAge + " to " + maximumAge);
        }
    }

    private static void requirePeakWithinGenerationAges(int minimumAge, int maximumAge, int peakFrom, int peakTo) {
        boolean isWithin = peakFrom >= minimumAge && peakTo <= maximumAge;
        if (!isWithin) {
            throw new IllegalArgumentException("peak ages must lie between the generation ages " + minimumAge
                    + " and " + maximumAge + ", was " + peakFrom + " to " + peakTo);
        }
    }

    private static void requireNotNegative(String description, int value) {
        if (value < 0) {
            throw new IllegalArgumentException(description + " must not be negative, was " + value);
        }
    }
}
