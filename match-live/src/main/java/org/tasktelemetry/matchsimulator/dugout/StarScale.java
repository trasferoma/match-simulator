package org.tasktelemetry.matchsimulator.dugout;

import org.tasktelemetry.matchsimulator.engine.team.PlayerAttributes;

public record StarScale(int floor, int fiveStarThreshold) {

    private static final int FULL_RANGE_FIVE_STAR_THRESHOLD = PlayerAttributes.MAX_VALUE
            - PlayerAttributes.MAX_VALUE / StarRater.MAX_STARS + 1;

    public StarScale {
        if (floor < PlayerAttributes.MIN_VALUE) {
            throw new IllegalArgumentException(
                    "floor must be at least " + PlayerAttributes.MIN_VALUE + ", was " + floor);
        }
        if (fiveStarThreshold > PlayerAttributes.MAX_VALUE) {
            throw new IllegalArgumentException(
                    "five star threshold must be at most " + PlayerAttributes.MAX_VALUE + ", was "
                            + fiveStarThreshold);
        }
        if (fiveStarThreshold - floor < StarRater.MAX_STARS - 1) {
            throw new IllegalArgumentException("five star threshold must be at least "
                    + (StarRater.MAX_STARS - 1) + " above the floor, were " + fiveStarThreshold + " and " + floor);
        }
    }

    public static StarScale fullRange() {
        return new StarScale(PlayerAttributes.MIN_VALUE, FULL_RANGE_FIVE_STAR_THRESHOLD);
    }

    public int starsFor(double rating) {
        long rounded = Math.round(rating);
        if (rounded <= floor) {
            return 1;
        }
        long span = fiveStarThreshold - floor;
        long steps = (rounded - floor) * (StarRater.MAX_STARS - 1);
        long stars = 1 + Math.floorDiv(steps, span);
        return (int) Math.min(stars, StarRater.MAX_STARS);
    }
}
