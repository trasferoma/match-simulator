package org.tasktelemetry.matchsimulator.narration.field;

import org.tasktelemetry.matchsimulator.engine.event.EventType;

public enum GameFlow {
    ACTION,
    STOPPED;

    public static GameFlow of(EventType type) {
        return switch (type) {
            case PASS_COMPLETED, DRIBBLE_COMPLETED, INTERCEPTION, TACKLE, BALL_CIRCULATED, CROSS_COMPLETED,
                    CROSS_FAILED, CLEARANCE, SHOT_SAVED, SHOT_OFF_TARGET, SHOT_BLOCKED, PLAYER_TIRED,
                    PLAYER_RECOVERED, PASS_OUT_OF_PLAY -> ACTION;
            case GOAL, KICK_OFF, KICK_OFF_AFTER_GOAL, SECOND_HALF_START, EXTRA_TIME_START,
                    EXTRA_TIME_SECOND_HALF_START, FOUL, FREE_KICK, FREE_KICK_CROSS,
                    CORNER_KICK, CROSS_DEFLECTED_TO_CORNER, GOAL_KICK, OFFSIDE, OFFSIDE_FREE_KICK, YELLOW_CARD,
                    SECOND_YELLOW_CARD, RED_CARD, INJURY, SUBSTITUTION, STYLE_CHANGED, PLAYER_MOVED,
                    STOPPAGE_ANNOUNCED, FIRST_HALF_END, REGULATION_TIME_END, EXTRA_TIME_FIRST_HALF_END,
                    EXTRA_TIME_END, SHOOTOUT_START, SHOOTOUT_KICK, MATCH_END, MATCH_SUSPENDED -> STOPPED;
        };
    }
}
