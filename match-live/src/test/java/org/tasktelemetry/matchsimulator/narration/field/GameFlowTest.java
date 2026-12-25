package org.tasktelemetry.matchsimulator.narration.field;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.EnumSet;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.engine.event.EventType;

class GameFlowTest {

    private static final Set<EventType> ACTIONS = EnumSet.of(EventType.PASS_COMPLETED, EventType.DRIBBLE_COMPLETED,
            EventType.INTERCEPTION, EventType.TACKLE, EventType.BALL_CIRCULATED, EventType.CROSS_COMPLETED,
            EventType.CROSS_FAILED, EventType.CLEARANCE, EventType.SHOT_SAVED, EventType.SHOT_OFF_TARGET,
            EventType.SHOT_BLOCKED, EventType.PLAYER_TIRED, EventType.PLAYER_RECOVERED,
            EventType.PASS_OUT_OF_PLAY);

    @Test
    void everyEventTypeIsEitherAnActionOrAStop() {
        for (EventType type : EventType.values()) {
            GameFlow expected = ACTIONS.contains(type) ? GameFlow.ACTION : GameFlow.STOPPED;
            assertThat(GameFlow.of(type)).as(type.name()).isEqualTo(expected);
        }
    }
}
