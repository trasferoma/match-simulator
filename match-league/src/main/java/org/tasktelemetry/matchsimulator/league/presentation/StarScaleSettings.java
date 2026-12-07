package org.tasktelemetry.matchsimulator.league.presentation;

public record StarScaleSettings(int fiveStarMargin) {

    private static final int DEFAULT_FIVE_STAR_MARGIN = 7;

    public StarScaleSettings {
        if (fiveStarMargin < 0) {
            throw new IllegalArgumentException("five star margin must not be negative, was " + fiveStarMargin);
        }
    }

    public static StarScaleSettings defaults() {
        int fiveStarMargin = DEFAULT_FIVE_STAR_MARGIN;
        return new StarScaleSettings(fiveStarMargin);
    }
}
