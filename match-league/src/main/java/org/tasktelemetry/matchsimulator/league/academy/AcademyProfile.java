package org.tasktelemetry.matchsimulator.league.academy;

import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.league.economy.PlayerContract;

public record AcademyProfile(int candidateCount, int maximumAdmitted, int minimumAge, int maximumAge,
        int contractYears, int levelGap, int levelSpread, int tolerance, int talentPercent, int talentBonus) {

    private static final int MAX_PERCENT = 100;

    private static final int DEFAULT_CANDIDATE_COUNT = 5;
    private static final int DEFAULT_MAXIMUM_ADMITTED = 2;
    private static final int DEFAULT_MINIMUM_AGE = 16;
    private static final int DEFAULT_MAXIMUM_AGE = 17;
    private static final int DEFAULT_CONTRACT_YEARS = 2;
    private static final int DEFAULT_LEVEL_GAP = 14;
    private static final int DEFAULT_LEVEL_SPREAD = 6;
    private static final int DEFAULT_TOLERANCE = 5;
    private static final int DEFAULT_TALENT_PERCENT = 1;
    private static final int DEFAULT_TALENT_BONUS = 22;

    public AcademyProfile {
        requireAtLeast("candidate count", candidateCount, 1);
        requireBetween("maximum admitted", maximumAdmitted, 1, candidateCount);
        requireBetween("minimum age", minimumAge, Player.MIN_AGE, Player.MAX_AGE);
        requireBetween("maximum age", maximumAge, Player.MIN_AGE, Player.MAX_AGE);
        requireMinimumAgeNotAboveMaximumAge(minimumAge, maximumAge);
        requireBetween("contract years", contractYears, PlayerContract.MIN_YEARS, PlayerContract.MAX_YEARS);
        requireAtLeast("level gap", levelGap, 0);
        requireAtLeast("level spread", levelSpread, 0);
        requireAtLeast("tolerance", tolerance, 0);
        requireBetween("talent percent", talentPercent, 0, MAX_PERCENT);
        requireAtLeast("talent bonus", talentBonus, 0);
    }

    public static AcademyProfile defaults() {
        return new AcademyProfile(DEFAULT_CANDIDATE_COUNT, DEFAULT_MAXIMUM_ADMITTED, DEFAULT_MINIMUM_AGE,
                DEFAULT_MAXIMUM_AGE, DEFAULT_CONTRACT_YEARS, DEFAULT_LEVEL_GAP, DEFAULT_LEVEL_SPREAD,
                DEFAULT_TOLERANCE, DEFAULT_TALENT_PERCENT, DEFAULT_TALENT_BONUS);
    }

    private static void requireAtLeast(String name, int value, int minimum) {
        if (value < minimum) {
            throw new IllegalArgumentException(name + " must be at least " + minimum + ", found " + value);
        }
    }

    private static void requireBetween(String name, int value, int minimum, int maximum) {
        if (value < minimum || value > maximum) {
            throw new IllegalArgumentException(name + " must be between " + minimum + " and " + maximum
                    + ", found " + value);
        }
    }

    private static void requireMinimumAgeNotAboveMaximumAge(int minimumAge, int maximumAge) {
        if (minimumAge > maximumAge) {
            throw new IllegalArgumentException("minimum age must not be above maximum age " + maximumAge
                    + ", found " + minimumAge);
        }
    }
}
