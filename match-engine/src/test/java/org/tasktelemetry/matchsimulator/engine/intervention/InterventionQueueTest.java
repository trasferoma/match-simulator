package org.tasktelemetry.matchsimulator.engine.intervention;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.state.Score;
import org.tasktelemetry.matchsimulator.engine.team.PlayStyle;

class InterventionQueueTest {

    private final InterventionQueue queue = new InterventionQueue();
    private final List<Intervention> executed = new ArrayList<>();

    @ParameterizedTest(name = "score {0}-0, still allowed {1}: executed {2} times")
    @CsvSource({"0, true, 1", "1, true, 0", "0, false, 0"})
    void aWaitingInterventionIsDroppedAfterAGoalOrWhenNoLongerValid(int homeGoals, boolean allowed, int times) {
        Intervention change = styleChangeOf(MatchSide.HOME);
        queue.keep(change, Score.goalless());

        queue.settle(new Score(homeGoals, 0), intervention -> allowed, executed::add);
        queue.settle(new Score(homeGoals, 0), intervention -> allowed, executed::add);

        assertThat(executed).hasSize(times);
    }

    @Test
    void theHomeSideIsServedFirst() {
        queue.keep(styleChangeOf(MatchSide.AWAY), Score.goalless());
        queue.keep(styleChangeOf(MatchSide.HOME), Score.goalless());

        queue.settle(Score.goalless(), intervention -> true, executed::add);

        assertThat(executed).extracting(Intervention::side).containsExactly(MatchSide.HOME, MatchSide.AWAY);
    }

    private static Intervention styleChangeOf(MatchSide side) {
        return new Intervention.StyleChange(side, PlayStyle.ATTACKING, ChangeReason.MANAGER_DECISION);
    }
}
