package org.tasktelemetry.matchsimulator.narration.quick;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.coach.human.DugoutSession;
import org.tasktelemetry.matchsimulator.coach.human.PlannedMoves;
import org.tasktelemetry.matchsimulator.coach.human.TeamSheet;
import org.tasktelemetry.matchsimulator.engine.MatchEngine;
import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.config.EngineConfig;
import org.tasktelemetry.matchsimulator.engine.event.EventDetail;
import org.tasktelemetry.matchsimulator.engine.event.EventType;
import org.tasktelemetry.matchsimulator.engine.event.MatchEvent;
import org.tasktelemetry.matchsimulator.engine.intervention.Intervention;
import org.tasktelemetry.matchsimulator.engine.intervention.InterventionResult;
import org.tasktelemetry.matchsimulator.engine.state.Score;
import org.tasktelemetry.matchsimulator.live.LiveMatch;
import org.tasktelemetry.matchsimulator.live.MatchObserver;
import org.tasktelemetry.matchsimulator.live.MatchPreparation;
import org.tasktelemetry.matchsimulator.live.PreparedMatch;
import org.tasktelemetry.matchsimulator.narration.ReferenceChronicle;

class LiveQuickMatchHumanCoachTest {

    private static final MatchSide USER = MatchSide.HOME;
    private static final long FIRST_SEED = 1;
    private static final long SEEDS_TO_TRY = 4000;
    private static final int NEVER = -1;
    private static final String OPEN = "open";
    private static final String GOAL_MARKER = "*** ";

    private final MatchPreparation preparation = MatchPreparation.standard();
    private final LiveMatch liveMatch = new LiveMatch(new MatchEngine(EngineConfig.defaults()));
    private final LiveQuickMatch quick = LiveQuickMatch.standard();
    private final QuickStopDetector detector = new QuickStopDetector(QuickStopConfig.defaults(), USER);

    @Test
    void withTheBallDeadTheDugoutOpensRightAfterTheStop() {
        long seed = ReferenceChronicle.SEED;
        List<List<MatchEvent>> deliveries = playProbe(seed);
        List<MatchEvent> halfTime = firstDeliveryWith(deliveries, EventType.FIRST_HALF_END);
        int halfTimeStop = indexAmongStops(deliveries, halfTime);

        Run run = playQuick(seed, halfTimeStop);

        List<String> calls = run.log();
        int opening = calls.indexOf(OPEN);
        assertThat(run.session().opens()).isEqualTo(1);
        assertThat(calls.get(opening - 1)).isEqualTo(RecordingQuickListener.STOPPED);
        assertThat(calls.subList(0, opening)).doesNotContain(RecordingQuickListener.CHRONICLE);
        assertThat(run.listener().stops().get(halfTimeStop).view().time()).isEqualTo(lastOf(halfTime).time());
        assertThat(run.listener().stops()).hasSize(stopsOf(deliveries).size());
        assertThat(calls).last().isEqualTo(RecordingQuickListener.FINISHED);
    }

    @Test
    void withTheBallLiveTheDugoutWaitsWithoutNewStopsAndTheChronicleArrivesBeforeItOpens() {
        Scenario scenario = findADismissalWithAPenaltyThatIsScored();

        Run run = playQuick(scenario.seed(), scenario.dismissalStopIndex());

        List<String> calls = run.log();
        int dismissalStop = indexOfTheOccurrence(calls, RecordingQuickListener.STOPPED, scenario.dismissalStopIndex());
        QuickChronicle chronicle = run.listener().chronicles().get(0);
        assertThat(run.session().opens()).isEqualTo(1);
        assertThat(calls.subList(dismissalStop + 1, dismissalStop + 3))
                .containsExactly(RecordingQuickListener.CHRONICLE, OPEN);
        assertThat(chronicle.view().score()).isEqualTo(scenario.scoreAfterThePenalty());
        assertThat(chronicle.lines()).anyMatch(line -> line.startsWith(GOAL_MARKER));
        assertThat(run.listener().stops()).hasSize(scenario.stopsInThePlainMatch() - 1);
        assertThat(calls).last().isEqualTo(RecordingQuickListener.FINISHED);
    }

    @Test
    void continuingAtEveryStopTheDugoutNeverOpensAndTheMatchGoesToTheEnd() {
        long seed = ReferenceChronicle.SEED;
        List<List<MatchEvent>> deliveries = playProbe(seed);

        Run run = playQuick(seed, NEVER);

        assertThat(run.session().opens()).isZero();
        assertThat(run.listener().stops()).hasSize(stopsOf(deliveries).size());
        assertThat(run.listener().finishedCount()).isEqualTo(1);
    }

    private Scenario findADismissalWithAPenaltyThatIsScored() {
        for (long seed = FIRST_SEED; seed < FIRST_SEED + SEEDS_TO_TRY; seed++) {
            Optional<Scenario> scenario = findScenarioIn(seed);
            if (scenario.isPresent()) {
                return scenario.get();
            }
        }
        throw new AssertionError("no match with a dismissal followed by a scored penalty in " + SEEDS_TO_TRY
                + " seeds");
    }

    private Optional<Scenario> findScenarioIn(long seed) {
        List<List<MatchEvent>> deliveries = playProbe(seed);
        for (int index = 0; index < deliveries.size() - 1; index++) {
            List<MatchEvent> dismissalDelivery = deliveries.get(index);
            List<MatchEvent> penaltyDelivery = deliveries.get(index + 1);
            boolean isTheScenario = awardsAPenaltyWithADismissal(dismissalDelivery)
                    && isAStopWithAGoal(penaltyDelivery);
            int dismissalStop = indexAmongStops(deliveries, dismissalDelivery);
            if (isTheScenario && dismissalStop >= 0) {
                Score score = scoreAfter(deliveries, index + 1);
                int stops = stopsOf(deliveries).size();
                return Optional.of(new Scenario(seed, dismissalStop, score, stops));
            }
        }
        return Optional.empty();
    }

    private boolean awardsAPenaltyWithADismissal(List<MatchEvent> delivery) {
        boolean hasDismissal = delivery.stream().anyMatch(event -> event.type().isDismissal());
        boolean hasPenaltyFoul = delivery.stream().anyMatch(this::isPenaltyFoul);
        boolean hasNoShotYet = delivery.stream().noneMatch(event -> event.type().isShot());
        return hasDismissal && hasPenaltyFoul && hasNoShotYet;
    }

    private boolean isPenaltyFoul(MatchEvent event) {
        return event.type() == EventType.FOUL && event.detail() instanceof EventDetail.Foul foul && foul.penalty();
    }

    private boolean isAStopWithAGoal(List<MatchEvent> delivery) {
        boolean hasGoal = delivery.stream().anyMatch(event -> event.type() == EventType.GOAL);
        return hasGoal && detector.reasonOf(delivery).isPresent();
    }

    private Score scoreAfter(List<List<MatchEvent>> deliveries, int lastDeliveryIndex) {
        Score score = Score.goalless();
        for (List<MatchEvent> delivery : deliveries.subList(0, lastDeliveryIndex + 1)) {
            for (MatchEvent event : delivery) {
                score = event.type() == EventType.GOAL ? score.withGoalBy(event.side()) : score;
            }
        }
        return score;
    }

    private List<List<MatchEvent>> stopsOf(List<List<MatchEvent>> deliveries) {
        return deliveries.stream()
                .filter(delivery -> detector.reasonOf(delivery).isPresent())
                .toList();
    }

    private int indexAmongStops(List<List<MatchEvent>> deliveries, List<MatchEvent> delivery) {
        return stopsOf(deliveries).indexOf(delivery);
    }

    private List<MatchEvent> firstDeliveryWith(List<List<MatchEvent>> deliveries, EventType type) {
        return deliveries.stream()
                .filter(delivery -> delivery.stream().anyMatch(event -> event.type() == type))
                .findFirst()
                .orElseThrow();
    }

    private MatchEvent lastOf(List<MatchEvent> delivery) {
        return delivery.get(delivery.size() - 1);
    }

    private int indexOfTheOccurrence(List<String> calls, String call, int occurrence) {
        int seen = 0;
        for (int index = 0; index < calls.size(); index++) {
            if (calls.get(index).equals(call) && seen++ == occurrence) {
                return index;
            }
        }
        throw new AssertionError("call " + call + " has no occurrence number " + occurrence);
    }

    private List<List<MatchEvent>> playProbe(long seed) {
        ScriptedSession idle = new ScriptedSession(new ArrayList<>());
        PreparedMatch prepared = handedOverToTheUser(idle);
        RecordingObserver observer = new RecordingObserver();
        liveMatch.play(prepared, seed, observer);
        return observer.deliveries();
    }

    private Run playQuick(long seed, int openingStop) {
        List<String> log = new ArrayList<>();
        ScriptedSession session = new ScriptedSession(log);
        OpeningAtStop script = new OpeningAtStop(openingStop, session);
        RecordingQuickListener listener = new RecordingQuickListener(log, script::answerTo);
        PreparedMatch prepared = handedOverToTheUser(session);
        QuickMatchView view = quick.createView(prepared, USER, session::isPauseRequested, listener);
        session.catchUpWith(view::catchUpForPause);
        quick.play(prepared, seed, view);
        return new Run(session, listener, log);
    }

    private PreparedMatch handedOverToTheUser(DugoutSession session) {
        PreparedMatch fresh = ReferenceChronicle.prepare(ReferenceChronicle.homeTeamFile(),
                ReferenceChronicle.awayTeamFile());
        return preparation.handControlTo(fresh, USER, session);
    }

    private record Scenario(long seed, int dismissalStopIndex, Score scoreAfterThePenalty, int stopsInThePlainMatch) {
    }

    private record Run(ScriptedSession session, RecordingQuickListener listener, List<String> log) {
    }

    private static final class OpeningAtStop {

        private final int openingStop;
        private final ScriptedSession session;
        private int stopsSeen;

        OpeningAtStop(int openingStop, ScriptedSession session) {
            this.openingStop = openingStop;
            this.session = session;
        }

        QuickDecision answerTo(QuickStop stop) {
            boolean isTheOpeningStop = stopsSeen == openingStop;
            stopsSeen++;
            if (!isTheOpeningStop) {
                return QuickDecision.CONTINUE;
            }
            session.requestPause();
            return QuickDecision.OPEN_DUGOUT;
        }
    }

    private static final class ScriptedSession implements DugoutSession {

        private final List<String> log;
        private Runnable catchUp = this::doNothing;
        private boolean pauseRequested;
        private int opens;

        ScriptedSession(List<String> log) {
            this.log = log;
        }

        void requestPause() {
            pauseRequested = true;
        }

        void catchUpWith(Runnable alignment) {
            catchUp = alignment;
        }

        int opens() {
            return opens;
        }

        @Override
        public boolean isPauseRequested() {
            return pauseRequested;
        }

        @Override
        public void prepareForPause() {
            catchUp.run();
        }

        @Override
        public List<Intervention> open(TeamSheet sheet, PlannedMoves plannedMoves) {
            opens++;
            pauseRequested = false;
            log.add(OPEN);
            return plannedMoves.accepted();
        }

        @Override
        public void showOutcomes(List<Intervention> moves, List<InterventionResult> results) {
        }

        private void doNothing() {
        }
    }

    private static final class RecordingObserver implements MatchObserver {

        private final List<List<MatchEvent>> deliveries = new ArrayList<>();

        @Override
        public void eventsHappened(List<MatchEvent> newEvents) {
            deliveries.add(newEvents);
        }

        @Override
        public void matchFinished() {
        }

        List<List<MatchEvent>> deliveries() {
            return deliveries;
        }
    }
}
