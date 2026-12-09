package org.tasktelemetry.matchsimulator.calibration.evolution;

public record RatingTargets(
        int meanFloorTenths,
        int meanCeilingTenths,
        int rangeFloorTenths,
        int rangeCeilingTenths,
        double minimumShareInRange) {

    public RatingTargets {
        requireOrdered("mean", meanFloorTenths, meanCeilingTenths);
        requireOrdered("range", rangeFloorTenths, rangeCeilingTenths);
        requireShare(minimumShareInRange);
    }

    public static RatingTargets defaults() {
        int meanFloorTenths = 58;
        int meanCeilingTenths = 62;
        int rangeFloorTenths = 45;
        int rangeCeilingTenths = 80;
        double minimumShareInRange = 0.90;
        return new RatingTargets(meanFloorTenths, meanCeilingTenths, rangeFloorTenths, rangeCeilingTenths,
                minimumShareInRange);
    }

    public boolean meanHolds(double meanTenths) {
        return meanTenths >= meanFloorTenths && meanTenths <= meanCeilingTenths;
    }

    public boolean isInRange(int ratingTenths) {
        return ratingTenths >= rangeFloorTenths && ratingTenths <= rangeCeilingTenths;
    }

    public boolean shareInRangeHolds(double shareInRange) {
        return shareInRange >= minimumShareInRange;
    }

    private static void requireOrdered(String field, int floor, int ceiling) {
        if (floor > ceiling) {
            throw new IllegalArgumentException(field + " floor must not exceed its ceiling, were " + floor
                    + " and " + ceiling);
        }
    }

    private static void requireShare(double share) {
        if (share < 0.0 || share > 1.0) {
            throw new IllegalArgumentException("minimum share in range must be between 0 and 1, was " + share);
        }
    }
}
