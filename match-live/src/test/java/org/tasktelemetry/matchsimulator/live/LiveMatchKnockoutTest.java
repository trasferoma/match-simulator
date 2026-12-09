package org.tasktelemetry.matchsimulator.live;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.stream.LongStream;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.coach.Coach;
import org.tasktelemetry.matchsimulator.coach.MatchCoaches;
import org.tasktelemetry.matchsimulator.coach.MatchMoment;
import org.tasktelemetry.matchsimulator.coach.TieBreakDraw;
import org.tasktelemetry.matchsimulator.coach.lineup.PreMatchDecision;
import org.tasktelemetry.matchsimulator.engine.MatchEngine;
import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.config.EngineConfig;
import org.tasktelemetry.matchsimulator.engine.event.EventType;
import org.tasktelemetry.matchsimulator.engine.event.MatchEvent;
import org.tasktelemetry.matchsimulator.engine.intervention.Intervention;
import org.tasktelemetry.matchsimulator.engine.team.Team;
import org.tasktelemetry.matchsimulator.narration.ReferenceChronicle;

class LiveMatchKnockoutTest {

    private static final long FIRST_SEED = 1;
    private static final long SEEDS_TO_TRY = 600;

    @Test
    void aKnockoutMatchDecidedByAShootoutDeliversTheShootoutEventsAndEndsWithTheMatchEnd() {
        Run run = runWhere(types -> types.contains(EventType.SHOOTOUT_START)).orElseThrow();

        List<EventType> types = typesOf(run.returned());
        assertThat(types).containsSubsequence(EventType.REGULATION_TIME_END, EventType.EXTRA_TIME_START,
                EventType.EXTRA_TIME_FIRST_HALF_END, EventType.EXTRA_TIME_SECOND_HALF_START,
                EventType.EXTRA_TIME_END, EventType.SHOOTOUT_START, EventType.SHOOTOUT_KICK, EventType.MATCH_END);
        assertThat(types).last().isEqualTo(EventType.MATCH_END);
        assertThat(run.observer().deliveredEvents()).isEqualTo(run.returned());
        assertThat(run.observer().finished()).isTrue();
    }

    @Test
    void aKnockoutMatchDecidedInRegulationTimeHasNoExtraTimeNorShootout() {
        Run run = runWhere(types -> !types.contains(EventType.REGULATION_TIME_END)).orElseThrow();

        List<EventType> types = typesOf(run.returned());
        assertThat(types).doesNotContain(EventType.EXTRA_TIME_START, EventType.SHOOTOUT_START,
                EventType.SHOOTOUT_KICK);
        assertThat(types).last().isEqualTo(EventType.MATCH_END);
    }

    @Test
    void theCoachesSeeTheShootoutEventsOnlyAsDeliveriesAndTheyAreClosedAtTheEnd() {
        Run run = runWhere(types -> types.contains(EventType.SHOOTOUT_START)).orElseThrow();

        List<MatchEvent> seenByTheCoach = run.homeCoach().seen();
        assertThat(seenByTheCoach).extracting(MatchEvent::type).contains(EventType.SHOOTOUT_KICK);
        assertThat(run.homeCoach().closed()).isTrue();
        assertThat(run.awayCoach().closed()).isTrue();
    }

    @Test
    void theSameSeedGivesTheSameKnockoutMatch() {
        Run first = runWhere(types -> types.contains(EventType.SHOOTOUT_START)).orElseThrow();

        List<MatchEvent> again = playKnockout(first.seed(), new RecordingCoach(), new RecordingCoach()).returned();

        assertThat(again).isEqualTo(first.returned());
    }

    private Optional<Run> runWhere(Predicate<List<EventType>> condition) {
        return LongStream.range(FIRST_SEED, FIRST_SEED + SEEDS_TO_TRY)
                .mapToObj(seed -> playKnockout(seed, new RecordingCoach(), new RecordingCoach()))
                .filter(run -> condition.test(typesOf(run.returned())))
                .findFirst();
    }

    private List<EventType> typesOf(List<MatchEvent> events) {
        return events.stream().map(MatchEvent::type).toList();
    }

    private Run playKnockout(long seed, RecordingCoach home, RecordingCoach away) {
        PreparedMatch base = ReferenceChronicle.prepare(ReferenceChronicle.homeTeamFile(),
                ReferenceChronicle.awayTeamFile());
        MatchCoaches coaches = new MatchCoaches(home, away);
        PreparedMatch prepared = new PreparedMatch(base.homeDecision(), base.awayDecision(), base.names(), coaches);
        LiveMatch liveMatch = new LiveMatch(new MatchEngine(EngineConfig.defaults()));
        RecordingObserver observer = new RecordingObserver();
        List<MatchEvent> returned = liveMatch.playKnockout(prepared, seed, observer);
        return new Run(seed, returned, observer, home, away);
    }

    private record Run(long seed, List<MatchEvent> returned, RecordingObserver observer, RecordingCoach homeCoach,
            RecordingCoach awayCoach) {
    }

    private static final class RecordingCoach implements Coach {

        private final List<MatchEvent> seen = new ArrayList<>();
        private boolean closed;

        @Override
        public void open(MatchSide side, PreMatchDecision own, Team opponent, TieBreakDraw draw) {
            closed = false;
        }

        @Override
        public List<Intervention> decide(List<MatchEvent> newEvents, MatchMoment moment) {
            seen.addAll(newEvents);
            return List.of();
        }

        @Override
        public void close() {
            closed = true;
        }

        List<MatchEvent> seen() {
            return seen;
        }

        boolean closed() {
            return closed;
        }
    }

    private static final class RecordingObserver implements MatchObserver {

        private final List<MatchEvent> delivered = new ArrayList<>();
        private boolean finished;

        @Override
        public void eventsHappened(List<MatchEvent> newEvents) {
            delivered.addAll(newEvents);
        }

        @Override
        public void matchFinished() {
            finished = true;
        }

        List<MatchEvent> deliveredEvents() {
            return delivered;
        }

        boolean finished() {
            return finished;
        }
    }
}
