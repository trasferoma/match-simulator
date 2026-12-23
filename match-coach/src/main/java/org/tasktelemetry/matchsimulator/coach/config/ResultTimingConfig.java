package org.tasktelemetry.matchsimulator.coach.config;

public record ResultTimingConfig(
        int riskBaseMinute,
        int riskMinutesPerGoalBehind,
        int protectLeadMinute,
        int riskInDrawMinute,
        int reserveHoldMinute,
        int precautionLeadToEnter,
        int precautionMinuteToEnter,
        int precautionLeadBelowWhichToLeave) {

    private static final int DEFAULT_PRECAUTION_LEAD_TO_ENTER = 3;
    private static final int DEFAULT_PRECAUTION_MINUTE_TO_ENTER = 60;
    private static final int DEFAULT_PRECAUTION_LEAD_BELOW_WHICH_TO_LEAVE = 2;

    public ResultTimingConfig {
        ConfigGuards.requireMinutesInMatch("risk base minute", riskBaseMinute);
        ConfigGuards.requireMinutesInMatch("risk minutes per goal behind", riskMinutesPerGoalBehind);
        ConfigGuards.requireMinutesInMatch("protect lead minute", protectLeadMinute);
        ConfigGuards.requireMinutesInMatch("risk in draw minute", riskInDrawMinute);
        ConfigGuards.requireMinutesInMatch("reserve hold minute", reserveHoldMinute);
        requirePrecautionLeadToEnterOfAtLeastOneGoal(precautionLeadToEnter);
        requirePrecautionMinuteNotNegative(precautionMinuteToEnter);
        requirePrecautionExitBelowEntry(precautionLeadToEnter, precautionLeadBelowWhichToLeave);
    }

    public ResultTimingConfig(int riskBaseMinute, int riskMinutesPerGoalBehind, int protectLeadMinute,
            int riskInDrawMinute, int reserveHoldMinute) {
        this(riskBaseMinute, riskMinutesPerGoalBehind, protectLeadMinute, riskInDrawMinute, reserveHoldMinute,
                DEFAULT_PRECAUTION_LEAD_TO_ENTER, DEFAULT_PRECAUTION_MINUTE_TO_ENTER,
                DEFAULT_PRECAUTION_LEAD_BELOW_WHICH_TO_LEAVE);
    }

    public static ResultTimingConfig defaults() {
        int riskBaseMinute = 85;
        int riskMinutesPerGoalBehind = 5;
        int protectLeadMinute = 85;
        int riskInDrawMinute = 80;
        int reserveHoldMinute = 80;
        return new ResultTimingConfig(riskBaseMinute, riskMinutesPerGoalBehind, protectLeadMinute,
                riskInDrawMinute, reserveHoldMinute);
    }

    private static void requirePrecautionLeadToEnterOfAtLeastOneGoal(int leadToEnter) {
        if (leadToEnter < 1) {
            throw new IllegalArgumentException("precaution lead to enter must be at least 1, was " + leadToEnter);
        }
    }

    private static void requirePrecautionMinuteNotNegative(int minute) {
        if (minute < 0) {
            throw new IllegalArgumentException("precaution minute to enter must not be negative, was " + minute);
        }
    }

    private static void requirePrecautionExitBelowEntry(int leadToEnter, int leadBelowWhichToLeave) {
        if (leadBelowWhichToLeave >= leadToEnter) {
            throw new IllegalArgumentException("precaution lead below which to leave " + leadBelowWhichToLeave
                    + " must be below the lead to enter " + leadToEnter);
        }
    }
}
