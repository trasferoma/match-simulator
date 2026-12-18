package org.tasktelemetry.matchsimulator.league.management.message;

import static org.tasktelemetry.matchsimulator.league.management.message.ManagementMessageMood.DISAPPOINTMENT;
import static org.tasktelemetry.matchsimulator.league.management.message.ManagementMessageMood.JOY;

public enum ManagementMessageReason {
    PROMOTION(JOY, 1),
    RELEGATION(DISAPPOINTMENT, 1),
    CUP_WON(JOY, 0),
    CUP_FINAL_REACHED(JOY, 0),
    LEADER_BEATEN(JOY, 3),
    CUP_UPSET_WIN(JOY, 1),
    CUP_UPSET_LOSS(DISAPPOINTMENT, 1),
    LEAGUE_UPSET_WIN(JOY, 3),
    LEAGUE_UPSET_LOSS(DISAPPOINTMENT, 3);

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
