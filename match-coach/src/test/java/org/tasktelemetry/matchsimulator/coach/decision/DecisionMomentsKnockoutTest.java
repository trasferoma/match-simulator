package org.tasktelemetry.matchsimulator.coach.decision;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.coach.KnockoutEvents;
import org.tasktelemetry.matchsimulator.coach.config.TimingConfig;
import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.event.EventType;
import org.tasktelemetry.matchsimulator.engine.event.MatchEvent;
import org.tasktelemetry.matchsimulator.engine.event.MatchTime;
import org.tasktelemetry.matchsimulator.engine.knockout.ShootoutKickOutcome;

class DecisionMomentsKnockoutTest {

    private final DecisionMoments moments = new DecisionMoments(TimingConfig.defaults());
    private final KnockoutEvents events = new KnockoutEvents();
    private final MatchTime before = KnockoutEvents.extraTimeFirstHalfAt(14, 50);

    @Test
    void theEndOfRegulationTimeIsAHalfTimeMoment() {
        List<MatchEvent> delivery = List.of(events.regulationTimeEnd());

        Optional<DecisionMoment> moment = moments.momentOf(before, delivery, MatchSide.HOME);

        assertThat(moment).contains(DecisionMoment.HALF_TIME);
    }

    @Test
    void theEndOfTheFirstExtraTimeHalfIsAHalfTimeMoment() {
        List<MatchEvent> delivery = List.of(events.extraTimeFirstHalfEnd());

        Optional<DecisionMoment> moment = moments.momentOf(before, delivery, MatchSide.AWAY);

        assertThat(moment).contains(DecisionMoment.HALF_TIME);
    }

    @Test
    void theEndOfExtraTimeIsNotAMomentBecauseTheShootoutFollows() {
        MatchTime late = KnockoutEvents.extraTimeSecondHalfAt(14, 50);
        List<MatchEvent> delivery = List.of(events.extraTimeEnd());

        Optional<DecisionMoment> moment = moments.momentOf(late, delivery, MatchSide.HOME);

        assertThat(moment).isEmpty();
    }

    @Test
    void thereIsNoMomentDuringTheShootout() {
        MatchTime atTheShootout = KnockoutEvents.extraTimeSecondHalfAt(15, 0);
        List<MatchEvent> kicks = List.of(
                events.shootoutKick(MatchSide.HOME, ShootoutKickOutcome.SCORED, 1, 0, 1),
                events.shootoutKick(MatchSide.AWAY, ShootoutKickOutcome.SAVED, 1, 0, 1));

        Optional<DecisionMoment> moment = moments.momentOf(atTheShootout, kicks, MatchSide.HOME);

        assertThat(moment).isEmpty();
    }

    @Test
    void thereIsNoMomentAtTheMatchEndAfterTheShootout() {
        MatchTime atTheShootout = KnockoutEvents.extraTimeSecondHalfAt(15, 0);
        List<MatchEvent> delivery = List.of(events.matchEndAfterTheShootout());

        Optional<DecisionMoment> moment = moments.momentOf(atTheShootout, delivery, MatchSide.HOME);

        assertThat(moment).isEmpty();
    }

    @Test
    void insideAnExtraTimeHalfThePeriodicCheckIsALateMatchMoment() {
        MatchTime at4 = KnockoutEvents.extraTimeFirstHalfAt(4, 40);
        List<MatchEvent> nextMinute = List.of(events.plain(EventType.BALL_CIRCULATED,
                KnockoutEvents.extraTimeFirstHalfAt(5, 5)));

        Optional<DecisionMoment> moment = moments.momentOf(at4, nextMinute, MatchSide.HOME);

        assertThat(moment).contains(DecisionMoment.SECOND_HALF);
    }
}
