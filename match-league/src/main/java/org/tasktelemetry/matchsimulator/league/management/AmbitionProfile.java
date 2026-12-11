package org.tasktelemetry.matchsimulator.league.management;

import org.tasktelemetry.matchsimulator.league.model.Ambition;

public record AmbitionProfile(int titlePercent, int highTablePercent, int midTablePercent) {

    private static final int WHOLE_GROUP_PERCENT = 100;
    private static final int HALF_PERCENT = WHOLE_GROUP_PERCENT / 2;
    private static final int MINIMUM_TITLE_POSITIONS = 1;

    public AmbitionProfile {
        requireIncreasingShares(titlePercent, highTablePercent, midTablePercent);
    }

    public static AmbitionProfile defaults() {
        int titlePercent = 10;
        int highTablePercent = 30;
        int midTablePercent = 70;
        return new AmbitionProfile(titlePercent, highTablePercent, midTablePercent);
    }

    public Ambition ambitionAt(int position, int groupSize) {
        requirePositionInGroup(position, groupSize);
        int lastTitlePosition = lastTitlePositionIn(groupSize);
        int lastHighTablePosition = positionsWithin(highTablePercent, groupSize);
        int lastMidTablePosition = positionsWithin(midTablePercent, groupSize);
        if (position <= lastTitlePosition) {
            return Ambition.TITLE;
        }
        if (position <= lastHighTablePosition) {
            return Ambition.HIGH_TABLE;
        }
        if (position <= lastMidTablePosition) {
            return Ambition.MID_TABLE;
        }
        return Ambition.SURVIVAL;
    }

    private int lastTitlePositionIn(int groupSize) {
        int titlePositions = positionsWithin(titlePercent, groupSize);
        return Math.max(MINIMUM_TITLE_POSITIONS, titlePositions);
    }

    private static int positionsWithin(int percent, int groupSize) {
        return (groupSize * percent + HALF_PERCENT) / WHOLE_GROUP_PERCENT;
    }

    private static void requireIncreasingShares(int titlePercent, int highTablePercent, int midTablePercent) {
        boolean increasing = 0 < titlePercent
                && titlePercent < highTablePercent
                && highTablePercent < midTablePercent
                && midTablePercent < WHOLE_GROUP_PERCENT;
        if (!increasing) {
            throw new IllegalArgumentException("ambition shares must satisfy 0 < title < high table < mid table < "
                    + WHOLE_GROUP_PERCENT + ", found " + titlePercent + ", " + highTablePercent + ", "
                    + midTablePercent);
        }
    }

    private static void requirePositionInGroup(int position, int groupSize) {
        boolean inGroup = position >= 1 && position <= groupSize;
        if (!inGroup) {
            throw new IllegalArgumentException("position must be between 1 and the group size " + groupSize
                    + ", found " + position);
        }
    }
}
