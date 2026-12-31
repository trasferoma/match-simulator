package org.tasktelemetry.matchsimulator.league.management.message;

import static org.tasktelemetry.matchsimulator.league.management.message.ManagementMessageMood.DISAPPOINTMENT;
import static org.tasktelemetry.matchsimulator.league.management.message.ManagementMessageMood.JOY;

public enum ManagementMessageReason {
    LEAGUE_WON(JOY, 0),
    PROMOTION(JOY, 1),
    RELEGATION(DISAPPOINTMENT, 1),
    CUP_WON(JOY, 0),
    CUP_FINAL_REACHED(JOY, 0),
    LEADER_BEATEN(JOY, 3),
    UNBEATEN_BY_HIGHER_AT_LOW_APPROVAL(JOY, 3),
    UNBEATEN_BY_HIGHER_AT_MEDIUM_APPROVAL(JOY, 3),
    UNBEATEN_BY_HIGHER_AT_HIGH_APPROVAL(JOY, 3),
    LOST_TO_LOWER_AT_LOW_APPROVAL(DISAPPOINTMENT, 3),
    LOST_TO_LOWER_AT_MEDIUM_APPROVAL(DISAPPOINTMENT, 3),
    LOST_TO_LOWER_AT_HIGH_APPROVAL(DISAPPOINTMENT, 3),
    CUP_UPSET_WIN(JOY, 1),
    CUP_UPSET_LOSS(DISAPPOINTMENT, 1),
    RISE_AT_LOW_APPROVAL(JOY, 3),
    RISE_AT_MEDIUM_APPROVAL(JOY, 3),
    RISE_AT_HIGH_APPROVAL(JOY, 3),
    DROP_AT_LOW_APPROVAL(DISAPPOINTMENT, 3),
    DROP_AT_MEDIUM_APPROVAL(DISAPPOINTMENT, 3),
    DROP_AT_HIGH_APPROVAL(DISAPPOINTMENT, 3);

    private final ManagementMessageMood mood;
    private final int argumentCount;

    ManagementMessageReason(ManagementMessageMood mood, int argumentCount) {
        this.mood = mood;
        this.argumentCount = argumentCount;
    }

    public ManagementMessageMood mood() {
        return mood;
    }

    public int argumentCount() {
        return argumentCount;
    }
}
