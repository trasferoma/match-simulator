package org.tasktelemetry.matchsimulator.coach.decision;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.coach.KnockoutEvents;
import org.tasktelemetry.matchsimulator.coach.config.AssessmentBand;
import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.event.EventType;
import org.tasktelemetry.matchsimulator.engine.knockout.ShootoutKickOutcome;
import org.tasktelemetry.matchsimulator.engine.team.PlayStyle;

class AutomaticCoachKnockoutTest {

    private static final int LAST_REGULATION_MINUTE = 89;
    private static final int FIRST_EXTRA_TIME_MINUTE = 90;

    private final KnockoutEvents knockout = new KnockoutEvents();

    @Test
    void theCoachIsNeverAskedToActDuringTheShootout() {
        CoachRun run = CoachRun.of(PlayStyle.BALANCED, AssessmentBand.EVEN, PlayStyle.BALANCED);
        run.playUntil(LAST_REGULATION_MINUTE);
        run.deliver(knockout.regulationTimeEnd());
        int decisionsBeforeTheShootout = run.decisions().size();

        run.deliver(knockout.extraTimeEnd());
        run.deliver(knockout.shootoutStart());
        run.deliver(knockout.shootoutKick(MatchSide.HOME, ShootoutKickOutcome.SCORED, 1, 0, 1));
        run.deliver(knockout.shootoutKick(MatchSide.AWAY, ShootoutKickOutcome.OFF_TARGET, 1, 0, 1));
        run.deliver(knockout.shootoutKick(MatchSide.HOME, ShootoutKickOutcome.SAVED, 1, 0, 2));
        run.deliver(knockout.matchEndAfterTheShootout());

        assertThat(run.decisions()).hasSize(decisionsBeforeTheShootout);
    }

    @Test
    void theDecisionsTakenInExtraTimeCarryTheMinuteOfTheMatchBeyondNinety() {
        CoachRun run = CoachRun.of(PlayStyle.BALANCED, AssessmentBand.EVEN, PlayStyle.BALANCED);
        run.playUntil(LAST_REGULATION_MINUTE);
        run.deliver(knockout.regulationTimeEnd());
        int decisionsInRegulationTime = run.decisions().size();

        run.deliver(knockout.plain(EventType.EXTRA_TIME_START, KnockoutEvents.extraTimeFirstHalfAt(0, 0)));
        run.deliver(knockout.plain(EventType.BALL_CIRCULATED, KnockoutEvents.extraTimeFirstHalfAt(1, 0)));
        run.deliver(knockout.plain(EventType.BALL_CIRCULATED, KnockoutEvents.extraTimeFirstHalfAt(2, 0)));

        assertThat(run.decisions().stream().skip(decisionsInRegulationTime))
                .allSatisfy(decision -> assertThat(decision.minute()).isGreaterThanOrEqualTo(FIRST_EXTRA_TIME_MINUTE));
    }

}
